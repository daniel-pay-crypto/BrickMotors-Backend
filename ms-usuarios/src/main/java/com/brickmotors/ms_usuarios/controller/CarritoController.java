package com.brickmotors.ms_usuarios.controller;

import com.brickmotors.ms_usuarios.config.Acceso;
import com.brickmotors.ms_usuarios.exception.ReglaNegocioException;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import com.brickmotors.ms_usuarios.dto.ItemPedidoRequest;
import com.brickmotors.ms_usuarios.dto.PedidoRequest;
import com.brickmotors.ms_usuarios.dto.PedidoResponse;
import com.brickmotors.ms_usuarios.dto.ProductoResponse;
import com.brickmotors.ms_usuarios.dto.UsuarioResponse;
import com.brickmotors.ms_usuarios.service.PedidoService;
import com.brickmotors.ms_usuarios.service.ProductoService;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/carrito")
public class CarritoController {
    private final ProductoService productos;
    private final PedidoService pedidos;

    public CarritoController(ProductoService productos, PedidoService pedidos) {
        this.productos = productos;
        this.pedidos = pedidos;
    }

    public record Linea(ProductoResponse producto, int cantidad) {}
    public record Cantidad(@NotNull @Min(1) Integer cantidad) {}

    @SuppressWarnings("unchecked")
    private Map<Long,Integer> items(HttpSession sesion) {
        var items = (Map<Long,Integer>) sesion.getAttribute("carrito");
        if (items == null) {
            items = new LinkedHashMap<>();
            sesion.setAttribute("carrito", items);
        }
        return items;
    }

    private List<Linea> lineas(Map<Long,Integer> items) {
        List<Linea> lineas = new ArrayList<>();
        for (var entry : items.entrySet()) {
            try {
                lineas.add(new Linea(productos.obtenerPorId(entry.getKey()), entry.getValue()));
            } catch (com.brickmotors.ms_usuarios.exception.ResourceNotFoundException ignored) {
                continue;
            }
        }
        items.keySet().retainAll(lineas.stream().map(linea -> linea.producto().id()).toList());
        return lineas;
    }

    @GetMapping
    @Acceso(Acceso.Nivel.PUBLICO)
    public List<Linea> listar(HttpSession sesion) {
        synchronized (sesion) { return lineas(items(sesion)); }
    }

    @PutMapping("/{id}")
    @Acceso(Acceso.Nivel.PUBLICO)
    public List<Linea> cambiar(@PathVariable Long id, @Valid @RequestBody Cantidad request,
            @RequestHeader("X-Brick-Client") String client, HttpSession sesion) {
        synchronized (sesion) {
            if (productos.obtenerPorId(id).stock() < request.cantidad())
                throw new ReglaNegocioException("No hay stock suficiente.");
            items(sesion).put(id, request.cantidad());
            return lineas(items(sesion));
        }
    }

    @DeleteMapping({"", "/{id}"})
    @Acceso(Acceso.Nivel.PUBLICO)
    public List<Linea> eliminar(@PathVariable(required=false) Long id,
            @RequestHeader("X-Brick-Client") String client, HttpSession sesion) {
        synchronized (sesion) {
            var items = items(sesion);
            if (id == null) items.clear(); else items.remove(id);
            return lineas(items);
        }
    }

    @PostMapping("/confirmar")
    @Acceso(Acceso.Nivel.SESION)
    public PedidoResponse confirmar(@RequestAttribute UsuarioResponse titular, HttpSession sesion) {
        synchronized (sesion) {
            var items = items(sesion);
            if (items.isEmpty()) throw new ReglaNegocioException("El carrito está vacío.");
            var lineas = items.entrySet().stream().map(e -> new ItemPedidoRequest(e.getKey(), e.getValue())).toList();
            var pedido = pedidos.crear(new PedidoRequest(titular.id(), lineas));
            items.clear();
            return pedido;
        }
    }
}
