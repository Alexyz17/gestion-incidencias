package com.alexvillar.incidencias.dto;

import com.alexvillar.incidencias.model.Usuario;

public record UsuarioResponse(Long id, String nombre, String email) {

    public static UsuarioResponse from(Usuario usuario) {
        return usuario == null ? null : new UsuarioResponse(usuario.getId(), usuario.getNombre(), usuario.getEmail());
    }
}
