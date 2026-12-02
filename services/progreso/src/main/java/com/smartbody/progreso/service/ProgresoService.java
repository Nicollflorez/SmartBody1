package com.smartbody.progreso.service;

import com.smartbody.progreso.agente.EventoMedidaRegistrada;
import com.smartbody.progreso.cliente.ClienteUsuarioYPlanes;
import com.smartbody.progreso.dto.MedidaRequest;
import com.smartbody.progreso.dto.MedidaResponse;
import com.smartbody.progreso.dto.PerfilResponse;
import com.smartbody.progreso.dto.ProgresoResponse;
import com.smartbody.progreso.entity.Medida;
import com.smartbody.progreso.notificacion.NotificacionService;
import com.smartbody.progreso.repository.MedidaRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** RF10: actualizacion de medidas e historial de progreso. */
@Service
public class ProgresoService {

    private final MedidaRepository medidaRepository;
    private final ClienteUsuarioYPlanes cliente;
    private final ApplicationEventPublisher eventos;
    private final NotificacionService notificaciones;

    public ProgresoService(MedidaRepository medidaRepository, ClienteUsuarioYPlanes cliente,
                           ApplicationEventPublisher eventos, NotificacionService notificaciones) {
        this.medidaRepository = medidaRepository;
        this.cliente = cliente;
        this.eventos = eventos;
        this.notificaciones = notificaciones;
    }

    @Transactional(readOnly = true)
    public ProgresoResponse consultar(Long usuarioId) {
        List<MedidaResponse> medidas = medidaRepository.findByUsuarioIdOrderByRegistradoEnAsc(usuarioId).stream()
                .map(MedidaResponse::desde)
                .toList();
        if (medidas.isEmpty()) {
            return new ProgresoResponse(medidas, null, null, null, null, null);
        }
        MedidaResponse primera = medidas.get(0);
        MedidaResponse ultima = medidas.get(medidas.size() - 1);
        double cambio = Math.round((ultima.pesoKg() - primera.pesoKg()) * 100.0) / 100.0;
        return new ProgresoResponse(medidas, primera.pesoKg(), ultima.pesoKg(), cambio, ultima.imc(),
                Imc.clasificar(ultima.imc()));
    }

    /** Medida registrada por el usuario desde la app; el peso nuevo se propaga a su perfil en auth. */
    @Transactional
    public MedidaResponse registrar(Long usuarioId, MedidaRequest peticion, PerfilResponse perfil) {
        Double altura = peticion.alturaCm() != null ? peticion.alturaCm()
                : perfil == null ? null : perfil.alturaCm();
        Double pesoAnterior = pesoAnterior(usuarioId);
        Medida medida = nuevaMedida(usuarioId, peticion.pesoKg(), altura);
        medida.setCinturaCm(peticion.cinturaCm());
        medida.setCaderaCm(peticion.caderaCm());
        medida.setPechoCm(peticion.pechoCm());
        medida.setBrazoCm(peticion.brazoCm());
        MedidaResponse guardada = MedidaResponse.desde(medidaRepository.save(medida));
        notificaciones.avisarPorPeso(usuarioId, pesoAnterior, peticion.pesoKg());
        cliente.actualizarPeso(usuarioId, peticion.pesoKg());
        // El agente de progreso corre tras confirmar la transaccion y no retrasa ni rompe esta respuesta.
        eventos.publishEvent(new EventoMedidaRegistrada(usuarioId));
        return guardada;
    }

    /**
     * Medida que nace de un cambio de peso o altura en el perfil (la llama auth al guardar el perfil).
     * Tambien avisa al usuario y activa al agente: cambiar el peso en el perfil cuenta como medida.
     */
    @Transactional
    public MedidaResponse registrarDesdePerfil(Long usuarioId, Double pesoKg, Double alturaCm) {
        Double pesoAnterior = pesoAnterior(usuarioId);
        MedidaResponse guardada = MedidaResponse.desde(medidaRepository.save(nuevaMedida(usuarioId, pesoKg, alturaCm)));
        if (pesoKg != null) {
            notificaciones.avisarPorPeso(usuarioId, pesoAnterior, pesoKg);
        }
        eventos.publishEvent(new EventoMedidaRegistrada(usuarioId));
        return guardada;
    }

    private Double pesoAnterior(Long usuarioId) {
        return medidaRepository.findFirstByUsuarioIdOrderByRegistradoEnDesc(usuarioId)
                .map(Medida::getPesoKg)
                .orElse(null);
    }

    private static Medida nuevaMedida(Long usuarioId, Double pesoKg, Double alturaCm) {
        Medida medida = new Medida();
        medida.setUsuarioId(usuarioId);
        medida.setPesoKg(pesoKg);
        medida.setAlturaCm(alturaCm);
        medida.setImc(Imc.calcular(pesoKg, alturaCm));
        return medida;
    }
}
