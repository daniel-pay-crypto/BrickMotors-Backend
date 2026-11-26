package com.brickmotors.ms_usuarios.controller;

import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.CacheControl;
import jakarta.validation.constraints.NotNull;
import jakarta.servlet.http.HttpServletRequest;
import com.brickmotors.ms_usuarios.model.Rol;
import com.brickmotors.ms_usuarios.config.SesionJwt;
import com.brickmotors.ms_usuarios.config.Acceso;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.brickmotors.ms_usuarios.dto.ActualizarUsuarioRequest;
import com.brickmotors.ms_usuarios.dto.LoginRequest;
import com.brickmotors.ms_usuarios.dto.UsuarioRequest;
import com.brickmotors.ms_usuarios.dto.UsuarioResponse;
import com.brickmotors.ms_usuarios.service.UsuarioService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/usuarios")
@Tag(name = "Usuarios", description = "Registro, login y administración de usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    private final SesionJwt sesiones;

    public UsuarioController(UsuarioService usuarioService, SesionJwt sesiones) {
        this.sesiones = sesiones;
        this.usuarioService = usuarioService;
    }

    @GetMapping
    @Operation(summary = "Listar usuarios")
    public ResponseEntity<List<UsuarioResponse>> listar() {
        return ResponseEntity.ok(usuarioService.listar());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un usuario por id")
    public ResponseEntity<UsuarioResponse> obtener(@PathVariable("id") Long id) {
        return ResponseEntity.ok(usuarioService.obtenerPorId(id));
    }

    @PostMapping
    @Operation(summary = "Registrar un usuario (rol CLIENTE)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Usuario creado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "409", description = "Correo ya registrado")
    })
    @Acceso(Acceso.Nivel.PUBLICO)
    public ResponseEntity<UsuarioResponse> registrar(@Valid @RequestBody UsuarioRequest request) {
        UsuarioResponse creado = usuarioService.registrar(request);
        return ResponseEntity.created(URI.create("/api/v1/usuarios/" + creado.id())).body(creado);
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Credenciales correctas"),
            @ApiResponse(responseCode = "401", description = "Correo o contraseña incorrectos")
    })
    @Acceso(Acceso.Nivel.PUBLICO)
    public ResponseEntity<SesionJwt.Credenciales> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http, @RequestHeader("X-Brick-Client") String client) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(sesiones.iniciar(http, usuarioService.login(request)));
    }

    @PostMapping("/renovar")
    @Acceso(Acceso.Nivel.PUBLICO)
    public ResponseEntity<?> renovar(HttpServletRequest http,
            @RequestHeader("X-Brick-Client") String client) {
        var credenciales = sesiones.renovar(http);
        return credenciales == null ? ResponseEntity.status(401).build()
                : ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(credenciales);
    }

    @PostMapping("/salir")
    @Acceso(Acceso.Nivel.PUBLICO)
    public ResponseEntity<Void> salir(HttpServletRequest http,
            @RequestHeader("X-Brick-Client") String client) {
        var session = http.getSession(false);
        if (session != null) session.invalidate();
        return ResponseEntity.noContent().build();
    }

    public record Personal(@Valid @NotNull UsuarioRequest usuario,
            @NotNull Rol rol) {}

    @PostMapping("/personal")
    @Transactional
    public ResponseEntity<UsuarioResponse> personal(@Valid @RequestBody Personal datos) {
        var creado = usuarioService.registrar(datos.usuario());
        var usuario = usuarioService.actualizar(creado.id(), new ActualizarUsuarioRequest(creado.nombre(), creado.correo(), datos.rol()));
        return ResponseEntity.created(URI.create("/api/v1/usuarios/" + usuario.id())).body(usuario);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar un usuario (panel de administración)")
    public ResponseEntity<UsuarioResponse> actualizar(@PathVariable("id") Long id,
                                                      @Valid @RequestBody ActualizarUsuarioRequest request) {
        return ResponseEntity.ok(usuarioService.actualizar(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar un usuario")
    public ResponseEntity<Void> eliminar(@PathVariable("id") Long id) {
        usuarioService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}