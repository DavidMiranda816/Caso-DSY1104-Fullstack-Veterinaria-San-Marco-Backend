package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.springframework.test.util.ReflectionTestUtils.getField;

import java.time.Clock;
import java.time.ZoneId;

import javax.sql.DataSource;

import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.orm.jpa.EntityManagerProxy;

import cl.veterinariasanmarcos.veterinaria_backend.repository.AtencionClinicaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MedicamentoIndicadoRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.VacunaAdministradaRepository;

class ServiciosClinicosInyeccionTest {

    @Test
    void creaLosServiciosClinicosConSusDependenciasSinDataSource() {
        try (var contexto = new AnnotationConfigApplicationContext()) {
            contexto.registerBean(AtencionClinicaRepository.class, () -> mock(AtencionClinicaRepository.class));
            contexto.registerBean(MedicamentoIndicadoRepository.class, () -> mock(MedicamentoIndicadoRepository.class));
            contexto.registerBean(VacunaAdministradaRepository.class, () -> mock(VacunaAdministradaRepository.class));
            contexto.registerBean(MascotaRepository.class, () -> mock(MascotaRepository.class));
            contexto.registerBean(SolicitudRepository.class, () -> mock(SolicitudRepository.class));
            contexto.registerBean(UsuarioRepository.class, () -> mock(UsuarioRepository.class));
            contexto.registerBean(EntityManagerFactory.class, () -> mock(EntityManagerFactory.class));
            contexto.register(AtencionClinicaService.class, AvisoVacunacionService.class);

            contexto.refresh();

            var atencionClinica = contexto.getBean(AtencionClinicaService.class);
            assertSame(contexto.getBean(AtencionClinicaRepository.class), getField(atencionClinica, "atenciones"));
            assertSame(contexto.getBean(MedicamentoIndicadoRepository.class), getField(atencionClinica, "medicamentos"));
            assertSame(contexto.getBean(VacunaAdministradaRepository.class), getField(atencionClinica, "vacunas"));
            assertSame(contexto.getBean(MascotaRepository.class), getField(atencionClinica, "mascotas"));
            assertSame(contexto.getBean(SolicitudRepository.class), getField(atencionClinica, "solicitudes"));
            assertSame(contexto.getBean(UsuarioRepository.class), getField(atencionClinica, "usuarios"));
            assertInstanceOf(EntityManagerProxy.class, getField(atencionClinica, "entityManager"));

            var avisoVacunacion = contexto.getBean(AvisoVacunacionService.class);
            assertSame(contexto.getBean(VacunaAdministradaRepository.class), getField(avisoVacunacion, "vacunas"));
            assertSame(contexto.getBean(UsuarioRepository.class), getField(avisoVacunacion, "usuarios"));

            var zona = ZoneId.of("America/Santiago");
            assertEquals(zona, assertInstanceOf(Clock.class, getField(atencionClinica, "clock")).getZone());
            assertEquals(zona, assertInstanceOf(Clock.class, getField(avisoVacunacion, "clock")).getZone());
            assertTrue(contexto.getBeansOfType(DataSource.class).isEmpty());
        }
    }
}
