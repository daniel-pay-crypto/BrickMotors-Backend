package com.brickmotors.ms_usuarios.config;

import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Acceso {
    Nivel value();
    enum Nivel { PUBLICO, SESION, PERSONAL }
}
