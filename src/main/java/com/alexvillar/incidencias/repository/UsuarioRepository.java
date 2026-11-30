package com.alexvillar.incidencias.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.alexvillar.incidencias.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
}
