package com.technovald.service.impl;

import com.technovald.dto.request.EmpleadoRegistroRequest;
import com.technovald.dto.request.EmpleadoUpdateRequest;
import com.technovald.dto.response.EmpleadoResponse;
import com.technovald.dto.response.RegistroPendienteResponse;
import com.technovald.entity.Empleado;
import com.technovald.entity.Persona;
import com.technovald.entity.Usuario;
import com.technovald.enums.PropositoCodigo;
import com.technovald.enums.RolUsuario;
import com.technovald.exception.BusinessRuleException;
import com.technovald.exception.DuplicateResourceException;
import com.technovald.mapper.EmpleadoMapper;
import com.technovald.mapper.PersonaMapper;
import com.technovald.repository.mysql.EmpleadoRepository;
import com.technovald.repository.mysql.PersonaRepository;
import com.technovald.repository.mysql.UsuarioRepository;
import com.technovald.security.CredentialGenerator;
import com.technovald.service.AuthCodeService;
import com.technovald.service.EmailNotifier;
import com.technovald.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmpleadoServiceImplTest {

    @Mock private EmpleadoRepository empleadoRepository;
    @Mock private PersonaRepository personaRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private PersonaMapper personaMapper;
    @Mock private EmpleadoMapper empleadoMapper;
    @Mock private CredentialGenerator credentialGenerator;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthCodeService authCodeService;
    @Mock private EmailService emailService;
    @Mock private EmailNotifier emailNotifier;

    @InjectMocks private EmpleadoServiceImpl empleadoService;

    private Persona persona;
    private Usuario usuario;
    private Empleado empleado;

    @BeforeEach
    void setUp() {
        persona = Persona.builder()
                .id(1L)
                .nombre("Luis")
                .apellido("Pino")
                .dni("87654321X")
                .email("luis@test.local")
                .telefono("600000003")
                .direccion("Calle Test 2")
                .activo(true)
                .build();
        usuario = Usuario.builder()
                .id(2L)
                .username("luis.pino")
                .password("oldHash")
                .rol(RolUsuario.TRABAJADOR)
                .persona(persona)
                .activo(true)
                .tokenVersion(0)
                .build();
        persona.setUsuario(usuario);
        empleado = Empleado.builder()
                .id(3L)
                .persona(persona)
                .rol(RolUsuario.TRABAJADOR)
                .activo(true)
                .build();

        lenient().doAnswer(inv -> {
            ((Runnable) inv.getArgument(0)).run();
            return null;
        }).when(emailNotifier).trasCommit(any());
    }

    private EmpleadoRegistroRequest registroRequest(RolUsuario rol) {
        return EmpleadoRegistroRequest.builder()
                .nombre("Luis")
                .apellido("Pino")
                .dni(" 87654321x ")
                .email(" Luis@Test.Local ")
                .telefono("600000003")
                .direccion("Calle Test 2")
                .rol(rol)
                .build();
    }

    @Test
    void creaEmpleadoPendienteYEmiteCodigo() {
        EmpleadoRegistroRequest request = registroRequest(RolUsuario.TRABAJADOR);
        when(personaRepository.existsByDni("87654321X")).thenReturn(false);
        when(personaRepository.existsByEmail("luis@test.local")).thenReturn(false);
        when(personaMapper.toEntity(request)).thenReturn(persona);
        when(credentialGenerator.generateUsername(eq("Luis"), eq("Pino"), any())).thenReturn("luis.pino");
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(authCodeService.emitir(any(Usuario.class), eq(PropositoCodigo.ACTIVACION_CUENTA)))
                .thenReturn("123456");

        RegistroPendienteResponse resultado = empleadoService.createEmpleado(request);

        assertEquals("luis.pino", resultado.getUsername());
        assertEquals("TRABAJADOR", resultado.getRol());
        assertEquals(RegistroPendienteResponse.ESTADO_PENDIENTE, resultado.getEstado());
        assertEquals(RegistroPendienteResponse.MENSAJE, resultado.getMensaje());

        ArgumentCaptor<Usuario> usuarioCaptor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(usuarioCaptor.capture());
        Usuario guardado = usuarioCaptor.getValue();
        assertEquals(RolUsuario.TRABAJADOR, guardado.getRol());
        assertEquals("hash", guardado.getPassword());
        assertFalse(guardado.getActivo());
        assertFalse(guardado.getEmailVerificado());

        verify(authCodeService).emitir(guardado, PropositoCodigo.ACTIVACION_CUENTA);
        verify(emailService).sendActivationCodeEmail(
                "luis@test.local", "luis.pino", "Luis", "123456");
        verify(empleadoRepository).save(any(Empleado.class));
    }

    @Test
    void rechazaRolClienteEnUnEmpleado() {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> empleadoService.createEmpleado(registroRequest(RolUsuario.CLIENTE)));

        assertTrue(ex.getMessage().contains("ADMIN o TRABAJADOR"));
        verifyNoInteractions(personaRepository, personaMapper, usuarioRepository, empleadoRepository,
                authCodeService, emailService);
    }

    @Test
    void rechazaDniDuplicado() {
        when(personaRepository.existsByDni("87654321X")).thenReturn(true);

        DuplicateResourceException ex = assertThrows(DuplicateResourceException.class,
                () -> empleadoService.createEmpleado(registroRequest(RolUsuario.TRABAJADOR)));

        assertTrue(ex.getMessage().contains("DNI"));
        verifyNoInteractions(personaMapper, usuarioRepository, empleadoRepository,
                authCodeService, emailService);
    }

    @Test
    void listaEmpleados() {
        EmpleadoResponse respuesta = EmpleadoResponse.builder().id(3L).build();
        when(empleadoRepository.findAllByOrderByIdAsc()).thenReturn(List.of(empleado));
        when(empleadoMapper.toResponseList(List.of(empleado))).thenReturn(List.of(respuesta));

        List<EmpleadoResponse> resultado = empleadoService.getAllEmpleados();

        assertEquals(1, resultado.size());
        assertSame(respuesta, resultado.get(0));
    }

    @Test
    void rechazaActualizacionConEmailDeOtraPersona() {
        EmpleadoUpdateRequest request = EmpleadoUpdateRequest.builder()
                .nombre("Luis").apellido("Pino").email("otro@test.local")
                .telefono("600000003").direccion("Calle Test 2").rol(RolUsuario.TRABAJADOR)
                .build();
        when(empleadoRepository.findById(3L)).thenReturn(Optional.of(empleado));
        when(personaRepository.existsByEmail("otro@test.local")).thenReturn(true);

        DuplicateResourceException ex = assertThrows(DuplicateResourceException.class,
                () -> empleadoService.updateEmpleado(3L, request));

        assertTrue(ex.getMessage().contains("email"));
        verify(personaRepository, never()).save(any(Persona.class));
    }

    @Test
    void emiteCodigoDeReseteoEInvalidaTokens() {
        when(empleadoRepository.findById(3L)).thenReturn(Optional.of(empleado));
        when(authCodeService.emitir(usuario, PropositoCodigo.RESET_PASSWORD)).thenReturn("654321");

        empleadoService.resetPassword(3L);

        assertEquals(1, usuario.getTokenVersion().intValue());
        verify(authCodeService).emitir(usuario, PropositoCodigo.RESET_PASSWORD);
        verify(emailService).sendPasswordResetCodeEmail(
                "luis@test.local", "luis.pino", "Luis", "654321");
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void desactivaEmpleadoPersonaYUsuario() {
        when(empleadoRepository.findById(3L)).thenReturn(Optional.of(empleado));

        empleadoService.desactivarEmpleado(3L);

        assertFalse(empleado.getActivo());
        assertFalse(persona.getActivo());
        assertFalse(usuario.getActivo());
        assertEquals(1, usuario.getTokenVersion().intValue());
        verify(empleadoRepository).save(empleado);
        verify(personaRepository).save(persona);
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void reactivaEmpleadoPersonaYUsuario() {
        empleado.setActivo(false);
        persona.setActivo(false);
        usuario.setActivo(false);
        when(empleadoRepository.findById(3L)).thenReturn(Optional.of(empleado));

        empleadoService.reactivarEmpleado(3L);

        assertTrue(empleado.getActivo());
        assertTrue(persona.getActivo());
        assertTrue(usuario.getActivo());
        verify(empleadoRepository).save(empleado);
        verify(personaRepository).save(persona);
        verify(usuarioRepository).save(usuario);
    }
}
