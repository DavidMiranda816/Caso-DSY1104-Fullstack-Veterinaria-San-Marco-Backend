package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import cl.veterinariasanmarcos.veterinaria_backend.dto.AtencionClinicaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.AtencionClinicaResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.AtencionClinicaUpdateRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.LineaClinicaAnulacionRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MedicamentoIndicadoCorrectionRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MedicamentoIndicadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MedicamentoIndicadoResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.VacunaAdministradaCorrectionRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.VacunaAdministradaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.VacunaAdministradaResponse;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import cl.veterinariasanmarcos.veterinaria_backend.model.AtencionClinica;
import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.MedicamentoIndicado;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.model.VacunaAdministrada;
import cl.veterinariasanmarcos.veterinaria_backend.repository.AtencionClinicaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MedicamentoIndicadoRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.VacunaAdministradaRepository;

@Service
@Transactional(readOnly = true)
public class AtencionClinicaService {
    private static final ZoneId ZONA_HORARIA = ZoneId.of("America/Santiago");

    private final AtencionClinicaRepository atenciones;
    private final MedicamentoIndicadoRepository medicamentos;
    private final VacunaAdministradaRepository vacunas;
    private final MascotaRepository mascotas;
    private final SolicitudRepository solicitudes;
    private final UsuarioRepository usuarios;
    private final Clock clock;
    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    public AtencionClinicaService(
            AtencionClinicaRepository atenciones,
            MedicamentoIndicadoRepository medicamentos,
            VacunaAdministradaRepository vacunas,
            MascotaRepository mascotas,
            SolicitudRepository solicitudes,
            UsuarioRepository usuarios) {
        this(atenciones, medicamentos, vacunas, mascotas, solicitudes, usuarios,
                Clock.system(ZONA_HORARIA));
    }

    public AtencionClinicaService(
            AtencionClinicaRepository atenciones,
            MedicamentoIndicadoRepository medicamentos,
            VacunaAdministradaRepository vacunas,
            MascotaRepository mascotas,
            SolicitudRepository solicitudes,
            UsuarioRepository usuarios,
            Clock clock) {
        this.atenciones = atenciones;
        this.medicamentos = medicamentos;
        this.vacunas = vacunas;
        this.mascotas = mascotas;
        this.solicitudes = solicitudes;
        this.usuarios = usuarios;
        this.clock = clock.withZone(ZONA_HORARIA);
    }

    @Transactional
    public AtencionClinicaResponse registrar(Long mascotaId, AtencionClinicaRequest request,
            Authentication authentication) {
        exigirEscritura(authentication);
        validarRequest(request);
        Usuario actor = actorActivo(authentication);

        if (mascotaId == null || mascotaId <= 0) {
            invalid("El identificador de la mascota es obligatorio y positivo");
        }
        Mascota mascota = mascotas.findByIdForUpdate(mascotaId)
                .orElseThrow(this::mascotaNoEncontrada);
        if (!Boolean.TRUE.equals(mascota.getActivo())) {
            throw conflicto("No se pueden registrar nuevas atenciones para una mascota inactiva");
        }

        Solicitud solicitud = resolverSolicitud(request.getSolicitudId(), mascota);
        validarCamposAtencion(request.getFechaAtencion(), request.getMotivoConsulta(),
                request.getDiagnostico(), request.getTratamiento(), request.getProximoControl(),
                request.getObservaciones());

        AtencionClinica atencion = new AtencionClinica();
        atencion.setMascota(mascota);
        atencion.setSolicitud(solicitud);
        aplicarCampos(atencion, request.getFechaAtencion(), request.getMotivoConsulta(),
                request.getDiagnostico(), request.getTratamiento(), request.getProximoControl(),
                request.getObservaciones());
        atencion.setRegistradoPor(actor);
        atencion.setActualizadoPor(actor);
        try {
            atencion = atenciones.saveAndFlush(atencion);
        } catch (DataIntegrityViolationException ex) {
            // La lectura previa puede conservar una instantánea anterior a la atención concurrente.
            if (ex.getCause() instanceof ConstraintViolationException violation
                    && ("uq_atenciones_clinicas_solicitud".equals(violation.getConstraintName())
                        || "atenciones_clinicas.uq_atenciones_clinicas_solicitud".equals(violation.getConstraintName()))) {
                throw conflicto("La solicitud ya tiene una atención clínica asociada");
            }
            throw ex;
        }

        for (MedicamentoIndicadoRequest medicamento : lista(request.getMedicamentos())) {
            medicamentos.save(crearMedicamento(atencion, medicamento, actor));
        }
        for (VacunaAdministradaRequest vacuna : lista(request.getVacunas())) {
            vacunas.save(crearVacuna(atencion, vacuna, actor));
        }
        return convertir(atencion);
    }

    public List<AtencionClinicaResponse> listarHistorial(Long mascotaId, Authentication authentication) {
        exigirLectura(authentication);
        resolverMascotaParaLectura(mascotaId, authentication);
        List<AtencionClinica> resultados = atenciones.findByMascotaIdOrderByFechaAtencionDescIdDesc(mascotaId);
        return convertirLista(resultados);
    }

    public AtencionClinicaResponse obtener(Long id, Authentication authentication) {
        exigirLectura(authentication);
        AtencionClinica atencion = atenciones.findByIdWithRelations(id)
                .orElseThrow(this::atencionNoEncontrada);
        validarAccesoMascota(atencion.getMascota(), authentication);
        return convertir(atencion);
    }

    public List<VacunaAdministradaResponse> listarVacunas(Long mascotaId, Authentication authentication) {
        exigirLectura(authentication);
        resolverMascotaParaLectura(mascotaId, authentication);
        return vacunas.findByMascotaIdOrderByFechaAdministracionDescIdDesc(mascotaId).stream()
                .map(this::convertir)
                .toList();
    }

    @Transactional
    public AtencionClinicaResponse actualizar(Long id, AtencionClinicaUpdateRequest request,
            Authentication authentication) {
        exigirEscritura(authentication);
        validarUpdate(request);
        Usuario actor = actorActivo(authentication);
        AtencionClinica atencion = atenciones.findByIdForUpdate(id)
                .orElseThrow(this::atencionNoEncontrada);
        validarVersion(atencion.getVersion(), request.getVersion());
        validarCamposAtencion(request.getFechaAtencion(), request.getMotivoConsulta(),
                request.getDiagnostico(), request.getTratamiento(), request.getProximoControl(),
                request.getObservaciones());
        aplicarCampos(atencion, request.getFechaAtencion(), request.getMotivoConsulta(),
                request.getDiagnostico(), request.getTratamiento(), request.getProximoControl(),
                request.getObservaciones());
        tocar(atencion, actor);
        return convertir(atencion);
    }

    @Transactional
    public MedicamentoIndicadoResponse agregarMedicamento(Long atencionId,
            MedicamentoIndicadoRequest request, Authentication authentication) {
        exigirEscritura(authentication);
        validarRequestMedicamento(request);
        Usuario actor = actorActivo(authentication);
        AtencionClinica atencion = atenciones.findByIdForUpdate(atencionId)
                .orElseThrow(this::atencionNoEncontrada);
        MedicamentoIndicado guardado = medicamentos.saveAndFlush(crearMedicamento(atencion, request, actor));
        tocar(atencion, actor);
        return convertir(guardado);
    }

    @Transactional
    public VacunaAdministradaResponse agregarVacuna(Long atencionId,
            VacunaAdministradaRequest request, Authentication authentication) {
        exigirEscritura(authentication);
        validarRequestVacuna(request);
        Usuario actor = actorActivo(authentication);
        AtencionClinica atencion = atenciones.findByIdForUpdate(atencionId)
                .orElseThrow(this::atencionNoEncontrada);
        VacunaAdministrada guardada = vacunas.saveAndFlush(crearVacuna(atencion, request, actor));
        tocar(atencion, actor);
        return convertir(guardada);
    }

    @Transactional
    public MedicamentoIndicadoResponse anularMedicamento(Long atencionId, Long id,
            LineaClinicaAnulacionRequest request, Authentication authentication) {
        exigirEscritura(authentication);
        validarAnulacion(request);
        Usuario actor = actorActivo(authentication);
        MedicamentoIndicado linea = medicamentos.findById(id).orElseThrow(this::medicamentoNoEncontrado);
        AtencionClinica atencion = bloquearAtencionDe(linea.getAtencion());
        validarAtencionSolicitada(atencionId, atencion);
        MedicamentoIndicado bloqueado = medicamentos.findByIdForUpdate(id)
                .orElseThrow(this::medicamentoNoEncontrado);
        validarLinea(bloqueado, atencion, request.getVersion());
        anular(bloqueado, request.getMotivoAnulacion(), actor);
        medicamentos.saveAndFlush(bloqueado);
        tocar(atencion, actor);
        return convertir(bloqueado);
    }

    @Transactional
    public VacunaAdministradaResponse anularVacuna(Long atencionId, Long id,
            LineaClinicaAnulacionRequest request, Authentication authentication) {
        exigirEscritura(authentication);
        validarAnulacion(request);
        Usuario actor = actorActivo(authentication);
        VacunaAdministrada linea = vacunas.findById(id).orElseThrow(this::vacunaNoEncontrada);
        AtencionClinica atencion = bloquearAtencionDe(linea.getAtencion());
        validarAtencionSolicitada(atencionId, atencion);
        VacunaAdministrada bloqueada = vacunas.findByIdForUpdate(id)
                .orElseThrow(this::vacunaNoEncontrada);
        validarLinea(bloqueada, atencion, request.getVersion());
        anular(bloqueada, request.getMotivoAnulacion(), actor);
        vacunas.saveAndFlush(bloqueada);
        tocar(atencion, actor);
        return convertir(bloqueada);
    }

    @Transactional
    public MedicamentoIndicadoResponse corregirMedicamento(Long atencionId, Long id,
            MedicamentoIndicadoCorrectionRequest request, Authentication authentication) {
        exigirEscritura(authentication);
        validarCorreccionMedicamento(request);
        Usuario actor = actorActivo(authentication);
        MedicamentoIndicado original = medicamentos.findById(id).orElseThrow(this::medicamentoNoEncontrado);
        AtencionClinica atencion = bloquearAtencionDe(original.getAtencion());
        validarAtencionSolicitada(atencionId, atencion);
        MedicamentoIndicado bloqueado = medicamentos.findByIdForUpdate(id)
                .orElseThrow(this::medicamentoNoEncontrado);
        validarLinea(bloqueado, atencion, request.getVersion());
        impedirReemplazoExistente(medicamentos.existsByReferenciaOriginalId(id));
        anular(bloqueado, request.getMotivoAnulacion(), actor);
        medicamentos.saveAndFlush(bloqueado);
        MedicamentoIndicado reemplazo = crearMedicamento(atencion, request.getReemplazo(), actor);
        reemplazo.setReferenciaOriginal(bloqueado);
        MedicamentoIndicado guardado = medicamentos.saveAndFlush(reemplazo);
        tocar(atencion, actor);
        return convertir(guardado);
    }

    @Transactional
    public VacunaAdministradaResponse corregirVacuna(Long atencionId, Long id,
            VacunaAdministradaCorrectionRequest request, Authentication authentication) {
        exigirEscritura(authentication);
        validarCorreccionVacuna(request);
        Usuario actor = actorActivo(authentication);
        VacunaAdministrada original = vacunas.findById(id).orElseThrow(this::vacunaNoEncontrada);
        AtencionClinica atencion = bloquearAtencionDe(original.getAtencion());
        validarAtencionSolicitada(atencionId, atencion);
        VacunaAdministrada bloqueada = vacunas.findByIdForUpdate(id)
                .orElseThrow(this::vacunaNoEncontrada);
        validarLinea(bloqueada, atencion, request.getVersion());
        impedirReemplazoExistente(vacunas.existsByReferenciaOriginalId(id));
        anular(bloqueada, request.getMotivoAnulacion(), actor);
        vacunas.saveAndFlush(bloqueada);
        VacunaAdministrada reemplazo = crearVacuna(atencion, request.getReemplazo(), actor);
        reemplazo.setReferenciaOriginal(bloqueada);
        VacunaAdministrada guardada = vacunas.saveAndFlush(reemplazo);
        tocar(atencion, actor);
        return convertir(guardada);
    }

    private Solicitud resolverSolicitud(Long solicitudId, Mascota mascota) {
        if (solicitudId == null) {
            return null;
        }
        Solicitud solicitud = solicitudes.findByIdForUpdate(solicitudId)
                .orElseThrow(() -> conflicto("La solicitud indicada no existe"));
        if (solicitud.getEstado() != EstadoSolicitud.COMPLETADA) {
            throw conflicto("La atención sólo puede asociarse a una solicitud COMPLETADA");
        }
        if (solicitud.getMascotaRelacionada() == null
                || !Objects.equals(solicitud.getMascotaRelacionada().getId(), mascota.getId())) {
            throw conflicto("La solicitud no pertenece a la mascota indicada");
        }
        if (atenciones.existsBySolicitudId(solicitudId)) {
            throw conflicto("La solicitud ya tiene una atención clínica asociada");
        }
        return solicitud;
    }

    private void validarAccesoMascota(Mascota mascota, Authentication authentication) {
        if (esCliente(authentication)
                && (mascota == null || mascota.getPropietario() == null
                        || !Objects.equals(mascota.getPropietario().getId(), idUsuario(authentication)))) {
            throw mascotaNoEncontrada();
        }
    }

    private Mascota resolverMascotaParaLectura(Long mascotaId, Authentication authentication) {
        return (esCliente(authentication)
                ? mascotas.findByIdAndPropietarioId(mascotaId, idUsuario(authentication))
                : mascotas.findById(mascotaId)).orElseThrow(this::mascotaNoEncontrada);
    }

    private AtencionClinica bloquearAtencionDe(AtencionClinica referencia) {
        if (referencia == null || referencia.getId() == null) {
            throw conflicto("La línea clínica no tiene una atención válida");
        }
        return atenciones.findByIdForUpdate(referencia.getId()).orElseThrow(this::atencionNoEncontrada);
    }

    private void validarAtencionSolicitada(Long atencionId, AtencionClinica atencion) {
        if (atencionId != null && !Objects.equals(atencionId, atencion.getId())) {
            throw conflicto("La línea clínica no pertenece a la atención indicada");
        }
    }

    private void validarLinea(MedicamentoIndicado linea, AtencionClinica atencion, Long version) {
        if (linea.getAtencion() == null || !Objects.equals(linea.getAtencion().getId(), atencion.getId())) {
            throw conflicto("La línea clínica no pertenece a la atención indicada");
        }
        validarVersion(linea.getVersion(), version);
        if (!linea.isVigente()) {
            throw conflicto("El registro clínico ya está anulado");
        }
    }

    private void validarLinea(VacunaAdministrada linea, AtencionClinica atencion, Long version) {
        if (linea.getAtencion() == null || !Objects.equals(linea.getAtencion().getId(), atencion.getId())) {
            throw conflicto("La línea clínica no pertenece a la atención indicada");
        }
        validarVersion(linea.getVersion(), version);
        if (!linea.isVigente()) {
            throw conflicto("El registro clínico ya está anulado");
        }
    }

    private void anular(MedicamentoIndicado linea, String motivo, Usuario actor) {
        linea.setVigente(false);
        linea.setFechaAnulacion(ahora());
        linea.setAnuladoPor(actor);
        linea.setMotivoAnulacion(normalizar(motivo));
        linea.setActualizadoPor(actor);
    }

    private void anular(VacunaAdministrada linea, String motivo, Usuario actor) {
        linea.setVigente(false);
        linea.setFechaAnulacion(ahora());
        linea.setAnuladoPor(actor);
        linea.setMotivoAnulacion(normalizar(motivo));
        linea.setActualizadoPor(actor);
    }

    private MedicamentoIndicado crearMedicamento(AtencionClinica atencion,
            MedicamentoIndicadoRequest request, Usuario actor) {
        validarRequestMedicamento(request);
        MedicamentoIndicado medicamento = new MedicamentoIndicado();
        medicamento.setAtencion(atencion);
        medicamento.setNombreHistorico(normalizar(request.getNombreHistorico()));
        medicamento.setPrincipioActivo(normalizarOpcional(request.getPrincipioActivo()));
        medicamento.setDosis(normalizarOpcional(request.getDosis()));
        medicamento.setFrecuencia(normalizarOpcional(request.getFrecuencia()));
        medicamento.setViaAdministracion(normalizarOpcional(request.getViaAdministracion()));
        medicamento.setDuracion(normalizarOpcional(request.getDuracion()));
        medicamento.setIndicaciones(normalizarOpcional(request.getIndicaciones()));
        medicamento.setVigente(true);
        medicamento.setRegistradoPor(actor);
        medicamento.setActualizadoPor(actor);
        return medicamento;
    }

    private VacunaAdministrada crearVacuna(AtencionClinica atencion,
            VacunaAdministradaRequest request, Usuario actor) {
        validarRequestVacuna(request);
        VacunaAdministrada vacuna = new VacunaAdministrada();
        vacuna.setAtencion(atencion);
        vacuna.setNombreHistorico(normalizar(request.getNombreHistorico()));
        vacuna.setCodigoHistorico(normalizarOpcional(request.getCodigoHistorico()));
        vacuna.setFechaAdministracion(request.getFechaAdministracion());
        vacuna.setProximaDosis(request.getProximaDosis());
        vacuna.setVencimientoProducto(request.getVencimientoProducto());
        vacuna.setLote(normalizarOpcional(request.getLote()));
        vacuna.setDosis(normalizarOpcional(request.getDosis()));
        vacuna.setObservaciones(normalizarOpcional(request.getObservaciones()));
        vacuna.setVigente(true);
        vacuna.setRegistradoPor(actor);
        vacuna.setActualizadoPor(actor);
        return vacuna;
    }

    private void aplicarCampos(AtencionClinica atencion, LocalDateTime fecha, String motivo,
            String diagnostico, String tratamiento, LocalDate proximoControl, String observaciones) {
        atencion.setFechaAtencion(fecha);
        atencion.setMotivoConsulta(normalizar(motivo));
        atencion.setDiagnostico(normalizar(diagnostico));
        atencion.setTratamiento(normalizarOpcional(tratamiento));
        atencion.setProximoControl(proximoControl);
        atencion.setObservaciones(normalizarOpcional(observaciones));
    }

    private void tocar(AtencionClinica atencion, Usuario actor) {
        atencion.setActualizadoPor(actor);
        atencion.setFechaActualizacion(ahora());
        Objects.requireNonNull(entityManager, "EntityManager es obligatorio en operaciones clÃ­nicas");
        entityManager.lock(atencion, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        atenciones.saveAndFlush(atencion);
    }

    private List<AtencionClinicaResponse> convertirLista(List<AtencionClinica> lista) {
        if (lista.isEmpty()) {
            return List.of();
        }
        List<Long> ids = lista.stream().map(AtencionClinica::getId).filter(Objects::nonNull).toList();
        Map<Long, List<MedicamentoIndicadoResponse>> medicamentosPorAtencion =
                medicamentos.findByAtencionIdInOrderByAtencionIdAscIdAsc(ids).stream()
                        .map(this::convertir)
                        .collect(Collectors.groupingBy(MedicamentoIndicadoResponse::getAtencionId));
        Map<Long, List<VacunaAdministradaResponse>> vacunasPorAtencion =
                vacunas.findByAtencionIdInOrderByAtencionIdAscFechaAdministracionDescIdDesc(ids).stream()
                        .map(this::convertir)
                        .collect(Collectors.groupingBy(VacunaAdministradaResponse::getAtencionId));
        return lista.stream().map(atencion -> convertir(atencion,
                medicamentosPorAtencion.getOrDefault(atencion.getId(), List.of()),
                vacunasPorAtencion.getOrDefault(atencion.getId(), List.of()))).toList();
    }

    private AtencionClinicaResponse convertir(AtencionClinica atencion) {
        List<MedicamentoIndicadoResponse> medicamentosDeAtencion = atencion.getId() == null
                ? List.of()
                : medicamentos.findByAtencionIdOrderByIdAsc(atencion.getId()).stream().map(this::convertir).toList();
        List<VacunaAdministradaResponse> vacunasDeAtencion = atencion.getId() == null
                ? List.of()
                : vacunas.findByAtencionIdOrderByFechaAdministracionDescIdDesc(atencion.getId()).stream()
                        .map(this::convertir).toList();
        return convertir(atencion, medicamentosDeAtencion, vacunasDeAtencion);
    }

    private AtencionClinicaResponse convertir(AtencionClinica atencion,
            List<MedicamentoIndicadoResponse> medicamentosDeAtencion,
            List<VacunaAdministradaResponse> vacunasDeAtencion) {
        return AtencionClinicaResponse.builder()
                .id(atencion.getId())
                .mascotaId(atencion.getMascota() == null ? null : atencion.getMascota().getId())
                .mascotaNombre(atencion.getMascota() == null ? null : atencion.getMascota().getNombre())
                .solicitudId(atencion.getSolicitud() == null ? null : atencion.getSolicitud().getId())
                .fechaAtencion(atencion.getFechaAtencion())
                .motivoConsulta(atencion.getMotivoConsulta())
                .diagnostico(atencion.getDiagnostico())
                .tratamiento(atencion.getTratamiento())
                .proximoControl(atencion.getProximoControl())
                .observaciones(atencion.getObservaciones())
                .registradoPorUsuarioId(id(atencion.getRegistradoPor()))
                .actualizadoPorUsuarioId(id(atencion.getActualizadoPor()))
                .fechaCreacion(atencion.getFechaCreacion())
                .fechaActualizacion(atencion.getFechaActualizacion())
                .version(atencion.getVersion())
                .medicamentos(medicamentosDeAtencion)
                .vacunas(vacunasDeAtencion)
                .build();
    }

    private MedicamentoIndicadoResponse convertir(MedicamentoIndicado medicamento) {
        return MedicamentoIndicadoResponse.builder()
                .id(medicamento.getId())
                .atencionId(id(medicamento.getAtencion()))
                .nombreHistorico(medicamento.getNombreHistorico())
                .principioActivo(medicamento.getPrincipioActivo())
                .dosis(medicamento.getDosis())
                .frecuencia(medicamento.getFrecuencia())
                .viaAdministracion(medicamento.getViaAdministracion())
                .duracion(medicamento.getDuracion())
                .indicaciones(medicamento.getIndicaciones())
                .vigente(medicamento.isVigente())
                .fechaAnulacion(medicamento.getFechaAnulacion())
                .anuladoPorUsuarioId(id(medicamento.getAnuladoPor()))
                .motivoAnulacion(medicamento.getMotivoAnulacion())
                .referenciaOriginalId(id(medicamento.getReferenciaOriginal()))
                .registradoPorUsuarioId(id(medicamento.getRegistradoPor()))
                .actualizadoPorUsuarioId(id(medicamento.getActualizadoPor()))
                .fechaCreacion(medicamento.getFechaCreacion())
                .fechaActualizacion(medicamento.getFechaActualizacion())
                .version(medicamento.getVersion())
                .build();
    }

    private VacunaAdministradaResponse convertir(VacunaAdministrada vacuna) {
        return VacunaAdministradaResponse.builder()
                .id(vacuna.getId())
                .atencionId(id(vacuna.getAtencion()))
                .nombreHistorico(vacuna.getNombreHistorico())
                .codigoHistorico(vacuna.getCodigoHistorico())
                .fechaAdministracion(vacuna.getFechaAdministracion())
                .proximaDosis(vacuna.getProximaDosis())
                .vencimientoProducto(vacuna.getVencimientoProducto())
                .lote(vacuna.getLote())
                .dosis(vacuna.getDosis())
                .observaciones(vacuna.getObservaciones())
                .vigente(vacuna.isVigente())
                .fechaAnulacion(vacuna.getFechaAnulacion())
                .anuladoPorUsuarioId(id(vacuna.getAnuladoPor()))
                .motivoAnulacion(vacuna.getMotivoAnulacion())
                .referenciaOriginalId(id(vacuna.getReferenciaOriginal()))
                .registradoPorUsuarioId(id(vacuna.getRegistradoPor()))
                .actualizadoPorUsuarioId(id(vacuna.getActualizadoPor()))
                .fechaCreacion(vacuna.getFechaCreacion())
                .fechaActualizacion(vacuna.getFechaActualizacion())
                .version(vacuna.getVersion())
                .build();
    }

    private Long id(Object entidad) {
        if (entidad instanceof Mascota mascota) return mascota.getId();
        if (entidad instanceof Solicitud solicitud) return solicitud.getId();
        if (entidad instanceof Usuario usuario) return usuario.getId();
        if (entidad instanceof AtencionClinica atencion) return atencion.getId();
        if (entidad instanceof MedicamentoIndicado medicamento) return medicamento.getId();
        if (entidad instanceof VacunaAdministrada vacuna) return vacuna.getId();
        return null;
    }

    private Usuario actorActivo(Authentication authentication) {
        Long id = idUsuario(authentication);
        return usuarios.findById(id)
                .filter(usuario -> Boolean.TRUE.equals(usuario.getActivo()))
                .orElseThrow(() -> new ApplicationException(ApplicationException.Type.UNAUTHENTICATED,
                        "La sesión no es válida"));
    }

    private void exigirLectura(Authentication authentication) {
        exigirRol(authentication, "CLIENTE", "RECEPCIONISTA", "ADMIN");
    }

    private void exigirEscritura(Authentication authentication) {
        exigirRol(authentication, "RECEPCIONISTA", "ADMIN");
    }

    private void exigirRol(Authentication authentication, String... roles) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ApplicationException(ApplicationException.Type.UNAUTHENTICATED,
                    "Debes iniciar sesión");
        }
        if (Arrays.stream(roles).noneMatch(rol -> authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + rol)))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permisos para esta operación");
        }
    }

    private boolean esCliente(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_CLIENTE"));
    }

    private Long idUsuario(Authentication authentication) {
        try {
            return Long.valueOf(authentication.getName());
        } catch (RuntimeException exception) {
            throw new ApplicationException(ApplicationException.Type.UNAUTHENTICATED,
                    "La sesión no es válida");
        }
    }

    private void validarRequest(AtencionClinicaRequest request) {
        if (request == null) invalid("Los datos de la atención son obligatorios");
        validarCamposAtencion(request.getFechaAtencion(), request.getMotivoConsulta(),
                request.getDiagnostico(), request.getTratamiento(), request.getProximoControl(),
                request.getObservaciones());
    }

    private void validarUpdate(AtencionClinicaUpdateRequest request) {
        if (request == null || request.getVersion() == null) invalid("La versión es obligatoria");
    }

    private void validarCamposAtencion(LocalDateTime fecha, String motivo, String diagnostico,
            String tratamiento, LocalDate proximoControl, String observaciones) {
        if (fecha == null || fecha.isAfter(ahora())) invalid("La fecha de atención no puede ser futura");
        if (motivo == null || motivo.isBlank()) invalid("El motivo de consulta es obligatorio");
        if (diagnostico == null || diagnostico.isBlank()) invalid("El diagnóstico es obligatorio");
        validarLongitud(motivo, 500, "El motivo de consulta supera el límite permitido");
        validarLongitud(diagnostico, 4000, "El diagnóstico supera el límite permitido");
        validarLongitud(tratamiento, 4000, "El tratamiento supera el límite permitido");
        validarLongitud(observaciones, 4000, "Las observaciones superan el límite permitido");
        if (proximoControl != null && proximoControl.isBefore(fecha.toLocalDate())) {
            invalid("El próximo control debe ser posterior o igual a la fecha de atención");
        }
    }

    private void validarRequestMedicamento(MedicamentoIndicadoRequest request) {
        if (request == null || request.getNombreHistorico() == null || request.getNombreHistorico().isBlank()) {
            invalid("El nombre histórico del medicamento es obligatorio");
        }
        validarLongitud(request.getNombreHistorico(), 200, "El nombre histórico del medicamento supera el límite permitido");
        validarLongitud(request.getPrincipioActivo(), 200, "El principio activo supera el límite permitido");
        validarLongitud(request.getDosis(), 100, "La dosis supera el límite permitido");
        validarLongitud(request.getFrecuencia(), 100, "La frecuencia supera el límite permitido");
        validarLongitud(request.getViaAdministracion(), 100, "La vía de administración supera el límite permitido");
        validarLongitud(request.getDuracion(), 100, "La duración supera el límite permitido");
        validarLongitud(request.getIndicaciones(), 4000, "Las indicaciones superan el límite permitido");
    }

    private void validarRequestVacuna(VacunaAdministradaRequest request) {
        if (request == null || request.getNombreHistorico() == null || request.getNombreHistorico().isBlank()) {
            invalid("El nombre histórico de la vacuna es obligatorio");
        }
        validarLongitud(request.getNombreHistorico(), 200, "El nombre histórico de la vacuna supera el límite permitido");
        validarLongitud(request.getCodigoHistorico(), 100, "El código histórico supera el límite permitido");
        validarLongitud(request.getLote(), 100, "El lote supera el límite permitido");
        validarLongitud(request.getDosis(), 100, "La dosis supera el límite permitido");
        validarLongitud(request.getObservaciones(), 4000, "Las observaciones superan el límite permitido");
        if (request.getFechaAdministracion() == null || request.getFechaAdministracion().isAfter(hoy())) {
            invalid("La fecha de administración no puede ser futura");
        }
        if (request.getProximaDosis() != null
                && request.getProximaDosis().isBefore(request.getFechaAdministracion())) {
            invalid("La próxima dosis no puede ser anterior a la administración");
        }
    }

    private void validarAnulacion(LineaClinicaAnulacionRequest request) {
        if (request == null || request.getVersion() == null || request.getMotivoAnulacion() == null
                || request.getMotivoAnulacion().isBlank()) {
            invalid("La versión y el motivo de anulación son obligatorios");
        }
    }

    private void validarCorreccionMedicamento(MedicamentoIndicadoCorrectionRequest request) {
        validarAnulacion(request == null ? null : convertir(request));
        validarRequestMedicamento(request.getReemplazo());
    }

    private void validarCorreccionVacuna(VacunaAdministradaCorrectionRequest request) {
        validarAnulacion(request == null ? null : convertir(request));
        validarRequestVacuna(request.getReemplazo());
    }

    private LineaClinicaAnulacionRequest convertir(MedicamentoIndicadoCorrectionRequest request) {
        if (request == null) return null;
        LineaClinicaAnulacionRequest resultado = new LineaClinicaAnulacionRequest();
        resultado.setVersion(request.getVersion());
        resultado.setMotivoAnulacion(request.getMotivoAnulacion());
        return resultado;
    }

    private LineaClinicaAnulacionRequest convertir(VacunaAdministradaCorrectionRequest request) {
        if (request == null) return null;
        LineaClinicaAnulacionRequest resultado = new LineaClinicaAnulacionRequest();
        resultado.setVersion(request.getVersion());
        resultado.setMotivoAnulacion(request.getMotivoAnulacion());
        return resultado;
    }

    private void validarVersion(Long actual, Long enviada) {
        if (actual == null || enviada == null || !actual.equals(enviada)) {
            throw conflicto("Los datos clínicos fueron modificados. Actualiza e intenta nuevamente");
        }
    }

    private void validarLongitud(String valor, int maximo, String mensaje) {
        if (valor != null && valor.length() > maximo) invalid(mensaje);
    }

    private void impedirReemplazoExistente(boolean existe) {
        if (existe) throw conflicto("El registro clínico ya tiene un reemplazo");
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(clock);
    }

    private LocalDate hoy() {
        return ahora().toLocalDate();
    }

    private String normalizar(String valor) {
        return valor == null ? null : valor.trim();
    }

    private String normalizarOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private <T> List<T> lista(List<T> valores) {
        if (valores == null) return Collections.emptyList();
        if (valores.stream().anyMatch(Objects::isNull)) {
            invalid("Las líneas clínicas no pueden contener elementos nulos");
        }
        return valores;
    }

    private void invalid(String mensaje) {
        throw new ApplicationException(ApplicationException.Type.INVALID_INPUT, mensaje);
    }

    private ApplicationException conflicto(String mensaje) {
        return new ApplicationException(ApplicationException.Type.CONFLICT, mensaje);
    }

    private ApplicationException mascotaNoEncontrada() {
        return new ApplicationException(ApplicationException.Type.NOT_FOUND, "Mascota no encontrada");
    }

    private ApplicationException atencionNoEncontrada() {
        return new ApplicationException(ApplicationException.Type.NOT_FOUND, "Atención clínica no encontrada");
    }

    private ApplicationException medicamentoNoEncontrado() {
        return new ApplicationException(ApplicationException.Type.NOT_FOUND, "Medicamento indicado no encontrado");
    }

    private ApplicationException vacunaNoEncontrada() {
        return new ApplicationException(ApplicationException.Type.NOT_FOUND, "Vacuna administrada no encontrada");
    }
}
