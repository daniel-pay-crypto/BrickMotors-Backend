package com.brickmotors.ms_usuarios;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.brickmotors.ms_usuarios.dto.ActualizarUsuarioRequest;
import com.brickmotors.ms_usuarios.dto.ItemPedidoRequest;
import com.brickmotors.ms_usuarios.dto.PedidoRequest;
import com.brickmotors.ms_usuarios.dto.UsuarioRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import com.brickmotors.ms_usuarios.model.Rol;
import com.brickmotors.ms_usuarios.service.UsuarioService;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TiendaHttpTest {
    @Autowired WebApplicationContext contexto;
    @Autowired ObjectMapper json;
    @Autowired UsuarioService usuarios;
    MockMvc api;
    MockHttpSession sesion;
    String bearer;
    final String base = "/api/v1/";

    @BeforeEach void preparar() {
        api = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    void ingresar(Rol rol) throws Exception {
        var usuario = usuarios.registrar(new UsuarioRequest("Ana Soto","compras@gmail.com","Prueba123!"));
        usuarios.actualizar(usuario.id(), new ActualizarUsuarioRequest(usuario.nombre(), usuario.correo(), rol));
        var resultado = api.perform(post(base + "usuarios/login").header("X-Brick-Client","web")
                .contentType(MediaType.APPLICATION_JSON).content("""
                {"correo":"compras@gmail.com","contrasena":"Prueba123!"}
                """)).andExpect(status().isOk()).andReturn();
        sesion = (MockHttpSession) resultado.getRequest().getSession(false);
        bearer = "Bearer " + json.readTree(resultado.getResponse().getContentAsString()).get("token").asString();
    }

    @Test void permisosRenovacionYCierre() throws Exception {
        api.perform(get(base + "usuarios")).andExpect(status().isUnauthorized());
        ingresar(Rol.CLIENTE);
        api.perform(get(base + "usuarios").session(sesion).header("Authorization",bearer)).andExpect(status().isForbidden());
        api.perform(post(base + "usuarios/renovar").session(sesion).header("X-Brick-Client","web"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.usuario.rol").value("CLIENTE"));
        api.perform(post(base + "usuarios/salir").session(sesion).header("X-Brick-Client","web")).andExpect(status().isNoContent());
        api.perform(get(base + "pedidos").header("Authorization",bearer)).andExpect(status().isUnauthorized());
    }

    @Test void carritoPedidoYCatalogo() throws Exception {
        ingresar(Rol.CLIENTE);
        api.perform(get(base + "productos/1")).andExpect(status().isOk());
        api.perform(put(base + "carrito/1").session(sesion).header("X-Brick-Client","web")
                .contentType(MediaType.APPLICATION_JSON).content("{\"cantidad\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].cantidad").value(1));
        api.perform(post(base + "carrito/confirmar").session(sesion).header("Authorization",bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(150000));
        api.perform(get(base + "pedidos").session(sesion).header("Authorization",bearer))
                .andExpect(jsonPath("$[0].nombreUsuario").value("Ana Soto"));
        api.perform(get(base + "carrito").session(sesion)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void vendedorGestionaCategoriasYContactoSinAccesoAUsuarios() throws Exception {
        ingresar(Rol.VENDEDOR);
        var nueva = api.perform(post(base + "categorias").session(sesion).header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Naves\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        api.perform(put(nueva).session(sesion).header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Espacio\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Espacio"));
        api.perform(delete(nueva).session(sesion).header("Authorization", bearer)).andExpect(status().isNoContent());
        api.perform(get(base + "usuarios").session(sesion).header("Authorization", bearer)).andExpect(status().isForbidden());
        var mensaje = api.perform(post(base + "contacto").contentType(MediaType.APPLICATION_JSON).content("""
                {"nombre":"Ana Soto","correo":"ana@gmail.com","mensaje":"Consulta sobre mi compra."}
                """)).andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        api.perform(patch(mensaje + "/leido").session(sesion).header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.leido").value(true));
        api.perform(delete(mensaje).session(sesion).header("Authorization", bearer)).andExpect(status().isNoContent());
    }

    @Test void clienteSoloAccedeASusPedidos() throws Exception {
        ingresar(Rol.CLIENTE);
        var otro = usuarios.registrar(new UsuarioRequest("Juan Soto","otro@gmail.com","Prueba123!"));
        var ajeno = contexto.getBean(com.brickmotors.ms_usuarios.service.PedidoService.class)
                .crear(new PedidoRequest(otro.id(), java.util.List.of(new ItemPedidoRequest(1L, 1))));
        api.perform(get(base + "pedidos/" + ajeno.id()).session(sesion).header("Authorization", bearer))
                .andExpect(status().isForbidden());
        api.perform(get(base + "pedidos?usuarioId=" + otro.id()).session(sesion).header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void administracionRequiereTokenValido() throws Exception {
        ingresar(Rol.ADMIN);
        api.perform(get(base + "usuarios").session(sesion).header("Authorization","Bearer invalido"))
                .andExpect(status().isUnauthorized());
        api.perform(get(base + "usuarios").session(sesion).header("Authorization",bearer)).andExpect(status().isOk());
    }
}
