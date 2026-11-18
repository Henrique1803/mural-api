package br.ufsc.mural.support;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import br.ufsc.mural.entity.Recado;
import br.ufsc.mural.entity.Role;
import br.ufsc.mural.entity.Usuario;

/** Dados de teste reutilizáveis. Não contém nenhuma credencial real. */
public final class Fixtures {

	private Fixtures() {
	}

	public static Role role(Role.Valor valor) {
		Role role = new Role();
		role.setRoleId(valor == Role.Valor.ADMIN ? 1L : 2L);
		role.setName(valor.name());
		return role;
	}

	public static Usuario usuario(String username, Role.Valor valor) {
		Usuario usuario = new Usuario();
		usuario.setUsuarioId(UUID.randomUUID());
		usuario.setUsername(username);
		usuario.setSenhaHash("hash-ficticio-de-teste");
		usuario.setRoles(Set.of(role(valor)));
		return usuario;
	}

	public static Usuario basico(String username) {
		return usuario(username, Role.Valor.BASIC);
	}

	public static Usuario admin() {
		return usuario("admin", Role.Valor.ADMIN);
	}

	public static Recado recado(Long id, Usuario autor, String conteudo) {
		Recado recado = new Recado();
		recado.setRecadoId(id);
		recado.setAutor(autor);
		recado.setConteudo(conteudo);
		recado.setCriadoEm(Instant.parse("2026-11-17T12:00:00Z"));
		return recado;
	}
}
