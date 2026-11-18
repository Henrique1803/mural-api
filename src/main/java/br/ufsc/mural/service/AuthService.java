package br.ufsc.mural.service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import br.ufsc.mural.dto.LoginRequest;
import br.ufsc.mural.dto.LoginResponse;
import br.ufsc.mural.entity.Role;
import br.ufsc.mural.entity.Usuario;

@Service
public class AuthService {

	private final UsuarioService usuarioService;
	private final PasswordEncoder passwordEncoder;
	private final JwtEncoder jwtEncoder;
	private final String issuer;
	private final long expiresInSeconds;

	/**
	 * Hash de uma senha aleatória, comparado quando o usuário não existe. Assim o login executa o BCrypt nos
	 * dois casos e leva o mesmo tempo, sem revelar pela latência quais nomes estão cadastrados (CWE-208).
	 */
	private final String hashFicticio;

	public AuthService(UsuarioService usuarioService, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
			@Value("${mural.jwt.issuer}") String issuer,
			@Value("${mural.jwt.expires-in-seconds}") long expiresInSeconds) {
		this.usuarioService = usuarioService;
		this.passwordEncoder = passwordEncoder;
		this.jwtEncoder = jwtEncoder;
		this.issuer = issuer;
		this.expiresInSeconds = expiresInSeconds;
		this.hashFicticio = passwordEncoder.encode(UUID.randomUUID().toString());
	}

	public LoginResponse login(LoginRequest request) {
		Optional<Usuario> usuario = usuarioService.buscarPorUsername(request.username());
		String hash = usuario.map(Usuario::getSenhaHash).orElse(hashFicticio);
		boolean senhaConfere = passwordEncoder.matches(request.senha(), hash);

		if (usuario.isEmpty() || !senhaConfere) {
			throw new BadCredentialsException("Credenciais inválidas");
		}
		return new LoginResponse(gerarToken(usuario.get()), expiresInSeconds);
	}

	private String gerarToken(Usuario usuario) {
		String scopes = usuario.getRoles().stream().map(Role::getName).collect(Collectors.joining(" "));
		Instant agora = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(issuer)
				.subject(usuario.getUsuarioId().toString())
				.issuedAt(agora)
				.expiresAt(agora.plusSeconds(expiresInSeconds))
				.claim("scope", scopes)
				.build();
		return jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
	}
}
