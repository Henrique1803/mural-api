package br.ufsc.mural.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;

import br.ufsc.mural.entity.Usuario;

/** Simula um usuário autenticado por JWT nos testes da camada web, sem chaves reais. */
public final class Tokens {

	private Tokens() {
	}

	public static JwtRequestPostProcessor tokenDe(Usuario usuario) {
		String scope = usuario.isAdmin() ? "SCOPE_ADMIN" : "SCOPE_BASIC";
		return jwt().jwt(j -> j.subject(usuario.getUsuarioId().toString()))
				.authorities(new SimpleGrantedAuthority(scope));
	}

	public static JwtRequestPostProcessor tokenComSubject(String subject) {
		return jwt().jwt(j -> j.subject(subject)).authorities(new SimpleGrantedAuthority("SCOPE_BASIC"));
	}
}
