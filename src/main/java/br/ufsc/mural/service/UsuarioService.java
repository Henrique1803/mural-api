package br.ufsc.mural.service;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.ufsc.mural.dto.CriarUsuarioRequest;
import br.ufsc.mural.entity.Role;
import br.ufsc.mural.entity.Usuario;
import br.ufsc.mural.exception.UsuarioJaExisteException;
import br.ufsc.mural.repository.RoleRepository;
import br.ufsc.mural.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UsuarioService {

	private final UsuarioRepository usuarioRepository;
	private final RoleRepository roleRepository;
	private final PasswordEncoder passwordEncoder;

	public Optional<Usuario> buscarPorUsername(String username) {
		return usuarioRepository.findByUsername(username);
	}

	public Optional<Usuario> buscarPorId(UUID id) {
		return usuarioRepository.findById(id);
	}

	public List<Usuario> listarTodos() {
		return usuarioRepository.findAll();
	}

	@Transactional
	public Usuario criar(CriarUsuarioRequest request) {
		return criarComRole(request.username(), request.senha(), Role.Valor.BASIC);
	}

	@Transactional
	public Usuario criarComRole(String username, String senha, Role.Valor valor) {
		if (usuarioRepository.existsByUsername(username)) {
			throw new UsuarioJaExisteException();
		}
		Role role = roleRepository.findByName(valor.name())
				.orElseThrow(() -> new IllegalStateException("Role não cadastrada: " + valor));

		Usuario usuario = new Usuario();
		usuario.setUsername(username);
		usuario.setSenhaHash(passwordEncoder.encode(senha));
		usuario.setRoles(Set.of(role));
		return usuarioRepository.save(usuario);
	}
}
