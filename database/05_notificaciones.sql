-- ============================================================
-- Smartbody - notificaciones de la app (peso, objetivo, ajustes, rutina y plan)
-- Migracion idempotente: se puede ejecutar varias veces sin perder datos.
-- Compatible con MySQL 8.4 (Docker) y MariaDB (XAMPP).
-- Ejecutar:  mysql -u root --default-character-set=utf8mb4 < database/05_notificaciones.sql
-- ============================================================

USE smartbody_db;

CREATE TABLE IF NOT EXISTS notificaciones (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    usuario_id  BIGINT        NOT NULL,
    tipo        VARCHAR(40)   NOT NULL,
    titulo      VARCHAR(120)  NOT NULL,
    mensaje     VARCHAR(500)  NOT NULL,
    creada_en   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    leida       TINYINT(1)    NOT NULL DEFAULT 0,
    entregada   TINYINT(1)    NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    -- Las pendientes de entregar al celular se buscan por usuario.
    KEY idx_notificaciones_usuario_entregada (usuario_id, entregada),
    KEY idx_notificaciones_usuario_fecha (usuario_id, creada_en),
    CONSTRAINT fk_notificaciones_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
