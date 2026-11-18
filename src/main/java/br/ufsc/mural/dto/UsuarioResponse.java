package br.ufsc.mural.dto;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import br.ufsc.mural.entity.Role;
import br.ufsc.mural.entity.Usuario;

/** Visão pública do usuário: nunca inclui o hash da senha. */
public record UsuarioResponse(UUID id, String username, Set<String> roles) {

	public static UsuarioResponse de(Usuario usuario) {
		return new UsuarioResponse(usuario.getUsuarioId(), usuario.getUsername(),
				usuario.getRoles().stream().map(Role::getName).collect(Collectors.toSet()));
	}
}
