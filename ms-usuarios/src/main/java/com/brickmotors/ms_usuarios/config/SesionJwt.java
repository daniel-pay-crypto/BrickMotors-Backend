package com.brickmotors.ms_usuarios.config;

import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.brickmotors.ms_usuarios.dto.UsuarioResponse;
import com.brickmotors.ms_usuarios.exception.ResourceNotFoundException;
import com.brickmotors.ms_usuarios.service.UsuarioService;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Service
public class SesionJwt {
    private final SecretKey clave;
    private final UsuarioService usuarios;

    public SesionJwt(@Value("${brick.jwt.secret:}") String secret, UsuarioService usuarios) {
        this.clave = secret.isBlank() ? Keys.secretKeyFor(SignatureAlgorithm.HS256)
                : Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.usuarios = usuarios;
    }

    public record Credenciales(UsuarioResponse usuario, String token) {}

    public Credenciales iniciar(HttpServletRequest request, UsuarioResponse usuario) {
        HttpSession anterior = request.getSession(false);
        Object carrito = anterior == null || anterior.getAttribute("usuario") != null ? null : anterior.getAttribute("carrito");
        if (anterior != null) anterior.invalidate();
        HttpSession session = request.getSession(true);
        session.setAttribute("carrito", carrito);
        session.setAttribute("vinculo", UUID.randomUUID().toString());
        session.setAttribute("usuario", usuario.id());
        session.setAttribute("limite", Instant.now().plusSeconds(28800));
        return emitir(usuario, session);
    }

    private Credenciales emitir(UsuarioResponse usuario, HttpSession sesion) {
        Instant ahora = Instant.now();
        String token = Jwts.builder().setIssuer("brickmotors").setSubject(usuario.id().toString())
                .claim("sid", sesion.getAttribute("vinculo")).claim("rol", usuario.rol()).setIssuedAt(Date.from(ahora))
                .setExpiration(Date.from(ahora.plusSeconds(600))).signWith(clave).compact();
        return new Credenciales(usuario, token);
    }

    public Credenciales renovar(HttpServletRequest request) {
        UsuarioResponse usuario = titular(request);
        return usuario == null ? null : emitir(usuario, request.getSession(false));
    }

    private UsuarioResponse titular(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("usuario") instanceof Long id)
                || !Instant.now().isBefore((Instant) session.getAttribute("limite"))) return null;
        try {
            UsuarioResponse usuario = usuarios.obtenerPorId(id);
            return usuario.activo() ? usuario : null;
        } catch (ResourceNotFoundException ex) {
            return null;
        }
    }

    public UsuarioResponse autenticar(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) return null;
        try {
            Claims claims = Jwts.parserBuilder().requireIssuer("brickmotors").setSigningKey(clave)
                    .build().parseClaimsJws(authorization.substring(7)).getBody();
            UsuarioResponse usuario = titular(request);
            return usuario != null && request.getSession(false).getAttribute("vinculo").equals(claims.get("sid", String.class))
                    && usuario.id().toString().equals(claims.getSubject()) ? usuario : null;
        } catch (JwtException | IllegalArgumentException ex) {
            return null;
        }
    }
}
