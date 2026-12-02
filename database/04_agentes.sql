-- ============================================================
-- Smartbody - agentes adaptativos (progreso y planes)
-- Migracion idempotente: se puede ejecutar varias veces sin perder datos.
-- Compatible con MySQL 8.4 (Docker) y MariaDB (XAMPP).
-- Ejecutar:  mysql -u root --default-character-set=utf8mb4 < database/04_agentes.sql
-- ============================================================

USE smartbody_db;

-- Sesiones de rutina marcadas como completadas por el usuario (adherencia medida).
CREATE TABLE IF NOT EXISTS sesiones_completadas (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    usuario_id    BIGINT      NOT NULL,
    rutina_id     BIGINT      NOT NULL,
    dia_rutina    INT         NOT NULL,
    fecha         DATE        NOT NULL,
    creado_en     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    -- Un usuario no puede marcar dos veces la misma sesion del mismo dia.
    UNIQUE KEY uk_sesion_dia (usuario_id, rutina_id, dia_rutina, fecha),
    KEY idx_sesiones_usuario_fecha (usuario_id, fecha),
    CONSTRAINT fk_sesiones_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_sesiones_rutina FOREIGN KEY (rutina_id) REFERENCES rutinas (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Factor de respuesta personal del agente de progreso (inicia en 1,0).
CREATE TABLE IF NOT EXISTS factor_respuesta (
    usuario_id        BIGINT      NOT NULL,
    factor            DOUBLE      NOT NULL DEFAULT 1.0,
    n_observaciones   INT         NOT NULL DEFAULT 0,
    actualizado_en    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (usuario_id),
    CONSTRAINT fk_factor_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Memoria de los agentes: percepciones, avisos, ajustes aplicados y recompensas.
CREATE TABLE IF NOT EXISTS agente_memoria (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    usuario_id        BIGINT       NOT NULL,
    agente            VARCHAR(20)  NOT NULL,
    objetivo          VARCHAR(20)  NULL,
    estado_percibido  VARCHAR(30)  NULL,
    accion            VARCHAR(40)  NOT NULL,
    referencia        VARCHAR(60)  NULL,
    parametros        JSON         NULL,
    recompensa        DOUBLE       NULL,
    creado_en         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    recompensa_en     DATETIME     NULL,
    PRIMARY KEY (id),
    KEY idx_memoria_usuario_objetivo (usuario_id, objetivo, accion),
    KEY idx_memoria_agente_recompensa (agente, accion, recompensa, creado_en),
    KEY idx_memoria_fecha (creado_en),
    CONSTRAINT fk_memoria_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Ajustes propuestos al plan o la rutina, con su estado y el resultado de aceptarlos.
CREATE TABLE IF NOT EXISTS ajustes_plan (
    id                     BIGINT        NOT NULL AUTO_INCREMENT,
    usuario_id             BIGINT        NOT NULL,
    accion                 VARCHAR(40)   NOT NULL,
    razon                  VARCHAR(500)  NOT NULL,
    parametros             JSON          NULL,
    estado                 VARCHAR(30)   NOT NULL,
    creado_en              DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resuelto_en            DATETIME      NULL,
    rutina_version_nueva   BIGINT        NULL,
    plan_version_nuevo     BIGINT        NULL,
    PRIMARY KEY (id),
    KEY idx_ajustes_usuario_estado (usuario_id, estado),
    KEY idx_ajustes_usuario_fecha (usuario_id, creado_en),
    CONSTRAINT ck_ajustes_estado CHECK (estado IN ('PROPUESTO', 'ACEPTADO', 'RECHAZADO', 'EXPIRADO', 'BLOQUEADA_POR_SALUD')),
    CONSTRAINT fk_ajustes_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_ajustes_rutina FOREIGN KEY (rutina_version_nueva) REFERENCES rutinas (id) ON DELETE SET NULL,
    CONSTRAINT fk_ajustes_plan FOREIGN KEY (plan_version_nuevo) REFERENCES planes_nutricionales (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Registro de los mensajes entre agentes. Un mensaje se guarda una vez por direccion (ENVIADO o RECIBIDO):
-- el emisor y el receptor comparten la tabla sin chocar, y el receptor detecta los duplicados.
CREATE TABLE IF NOT EXISTS agente_mensajes (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    mensaje_id  VARCHAR(36)  NOT NULL,
    direccion   VARCHAR(10)  NOT NULL,
    emisor      VARCHAR(20)  NOT NULL,
    receptor    VARCHAR(20)  NOT NULL,
    tipo        VARCHAR(40)  NOT NULL,
    contenido   JSON         NULL,
    estado      VARCHAR(20)  NOT NULL,
    creado_en   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_mensaje_direccion (mensaje_id, direccion),
    KEY idx_mensajes_tipo_estado (tipo, estado),
    KEY idx_mensajes_fecha (creado_en)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ------------------------------------------------------------
-- Columnas nuevas en predicciones (sin tocar los registros existentes).
-- Se comprueba antes con information_schema porque MySQL 8.4 no admite ADD COLUMN IF NOT EXISTS.
-- ------------------------------------------------------------

SET @existe = (SELECT COUNT(*) FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = 'smartbody_db' AND TABLE_NAME = 'predicciones' AND COLUMN_NAME = 'semanas_ajustadas');
SET @sql = IF(@existe = 0, 'ALTER TABLE predicciones ADD COLUMN semanas_ajustadas DECIMAL(6,1) NULL', 'SELECT 1');
PREPARE sentencia FROM @sql; EXECUTE sentencia; DEALLOCATE PREPARE sentencia;

SET @existe = (SELECT COUNT(*) FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = 'smartbody_db' AND TABLE_NAME = 'predicciones' AND COLUMN_NAME = 'fecha_ajustada');
SET @sql = IF(@existe = 0, 'ALTER TABLE predicciones ADD COLUMN fecha_ajustada DATE NULL', 'SELECT 1');
PREPARE sentencia FROM @sql; EXECUTE sentencia; DEALLOCATE PREPARE sentencia;

SET @existe = (SELECT COUNT(*) FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = 'smartbody_db' AND TABLE_NAME = 'predicciones' AND COLUMN_NAME = 'factor_aplicado');
SET @sql = IF(@existe = 0, 'ALTER TABLE predicciones ADD COLUMN factor_aplicado DOUBLE NULL', 'SELECT 1');
PREPARE sentencia FROM @sql; EXECUTE sentencia; DEALLOCATE PREPARE sentencia;

SET @existe = (SELECT COUNT(*) FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = 'smartbody_db' AND TABLE_NAME = 'predicciones' AND COLUMN_NAME = 'adherencia_declarada_pct');
SET @sql = IF(@existe = 0, 'ALTER TABLE predicciones ADD COLUMN adherencia_declarada_pct DOUBLE NULL', 'SELECT 1');
PREPARE sentencia FROM @sql; EXECUTE sentencia; DEALLOCATE PREPARE sentencia;

-- Indice por usuario y fecha para la consulta del agente sobre la estimacion vigente.
SET @existe = (SELECT COUNT(*) FROM information_schema.STATISTICS
               WHERE TABLE_SCHEMA = 'smartbody_db' AND TABLE_NAME = 'predicciones' AND INDEX_NAME = 'idx_predicciones_usuario_fecha');
SET @sql = IF(@existe = 0, 'CREATE INDEX idx_predicciones_usuario_fecha ON predicciones (usuario_id, fecha_prediccion)', 'SELECT 1');
PREPARE sentencia FROM @sql; EXECUTE sentencia; DEALLOCATE PREPARE sentencia;
