package com.brickmotors.ms_usuarios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import com.brickmotors.ms_usuarios.config.SesionJwt;
import com.brickmotors.ms_usuarios.dto.UsuarioResponse;
import com.brickmotors.ms_usuarios.service.UsuarioService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class SesionJwtTest {
    @Test void compruebaExpiracionFirmaYVinculoDeSesion() {
        var clave = Keys.secretKeyFor(SignatureAlgorithm.HS256);
        var usuarios = mock(UsuarioService.class);
        var usuario = new UsuarioResponse(8L, "Ana", "ana@gmail.com", "CLIENTE", false, true, null);
        when(usuarios.obtenerPorId(8L)).thenReturn(usuario);
        var servicio = new SesionJwt(Base64.getEncoder().encodeToString(clave.getEncoded()), usuarios);
        var request = new MockHttpServletRequest();
        var credenciales = servicio.iniciar(request, usuario);
        request.addHeader("Authorization", "Bearer " + credenciales.token());
        assertEquals(usuario, servicio.autenticar(request));
        var nuevaSesion = new MockHttpServletRequest();
        servicio.iniciar(nuevaSesion, usuario);
        nuevaSesion.addHeader("Authorization", "Bearer " + credenciales.token());
        assertNull(servicio.autenticar(nuevaSesion));
        var vencido = Jwts.builder().setSubject("8").setIssuer("brickmotors")
                .claim("sid", request.getSession().getAttribute("vinculo"))
                .setExpiration(Date.from(Instant.now().minusSeconds(1))).signWith(clave).compact();
        request.removeHeader("Authorization");
        request.addHeader("Authorization", "Bearer " + vencido);
        assertNull(servicio.autenticar(request));
        request.getSession().setAttribute("limite", Instant.now().minusSeconds(1));
        assertNull(servicio.renovar(request));
    }
}
