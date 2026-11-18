package br.ufsc.mural.service;

import static br.ufsc.mural.support.Fixtures.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import br.ufsc.mural.dto.CriarUsuarioRequest;
import br.ufsc.mural.entity.Role;
import br.ufsc.mural.entity.Usuario;
import br.ufsc.mural.exception.UsuarioJaExisteException;
import br.ufsc.mural.repository.RoleRepository;
import br.ufsc.mural.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
@DisplayName("UsuarioService")
class UsuarioServiceTest {

	private static final String SENHA = "senha-de-teste-123";

	@Mock
	private UsuarioRepository usuarioRepository;

	@Mock
	private RoleRepository roleRepository;

	// Encoder real com custo baixo: testa o hash de verdade sem deixar o teste lento
	private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

	private UsuarioService usuarioService;

	@BeforeEach
	void setUp() {
		usuarioService = new UsuarioService(usuarioRepository, roleRepository, passwordEncoder);
	}

	@Nested
	@DisplayName("criar")
	class Criar {

		@Test
		@DisplayName("deve armazenar apenas o hash da senha, nunca o texto puro")
		void deveArmazenarHash() {
			when(roleRepository.findByName("BASIC")).thenReturn(Optional.of(role(Role.Valor.BASIC)));
			when(usuarioRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

			Usuario criado = usuarioService.criar(new CriarUsuarioRequest("maria", SENHA));

			assertThat(criado.getSenhaHash()).isNotEqualTo(SENHA).startsWith("$2");
			assertThat(passwordEncoder.matches(SENHA, criado.getSenhaHash())).isTrue();
		}

		@Test
		@DisplayName("deve criar usuário público sempre com perfil BASIC")
		void deveCriarComPerfilBasic() {
			when(roleRepository.findByName("BASIC")).thenReturn(Optional.of(role(Role.Valor.BASIC)));
			when(usuarioRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

			Usuario criado = usuarioService.criar(new CriarUsuarioRequest("maria", SENHA));

			assertThat(criado.isAdmin()).isFalse();
			assertThat(criado.getRoles()).extracting(Role::getName).containsExactly("BASIC");
		}

		@Test
		@DisplayName("deve recusar nome de usuário já cadastrado")
		void deveRecusarDuplicado() {
			when(usuarioRepository.existsByUsername("maria")).thenReturn(true);

			assertThatThrownBy(() -> usuarioService.criar(new CriarUsuarioRequest("maria", SENHA)))
					.isInstanceOf(UsuarioJaExisteException.class);
			verify(usuarioRepository, never()).save(any());
		}

		@Test
		@DisplayName("deve falhar se o perfil não estiver cadastrado no banco")
		void deveFalharSemPerfil() {
			when(roleRepository.findByName("BASIC")).thenReturn(Optional.empty());

			assertThatThrownBy(() -> usuarioService.criar(new CriarUsuarioRequest("maria", SENHA)))
					.isInstanceOf(IllegalStateException.class);
			verify(usuarioRepository, never()).save(any());
		}
	}

	@Nested
	@DisplayName("criarComRole")
	class CriarComRole {

		@Test
		@DisplayName("deve criar administrador com perfil ADMIN")
		void deveCriarAdmin() {
			when(roleRepository.findByName("ADMIN")).thenReturn(Optional.of(role(Role.Valor.ADMIN)));
			when(usuarioRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

			Usuario criado = usuarioService.criarComRole("admin", SENHA, Role.Valor.ADMIN);

			assertThat(criado.isAdmin()).isTrue();
		}
	}
}
