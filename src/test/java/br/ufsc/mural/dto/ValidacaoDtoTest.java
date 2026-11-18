package br.ufsc.mural.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/** Regras de validação de entrada declaradas nos DTOs. */
@DisplayName("Validação dos DTOs")
class ValidacaoDtoTest {

	private static ValidatorFactory factory;
	private static Validator validator;

	@BeforeAll
	static void setUp() {
		factory = Validation.buildDefaultValidatorFactory();
		validator = factory.getValidator();
	}

	@AfterAll
	static void tearDown() {
		factory.close();
	}

	private static Set<String> camposInvalidos(Object dto) {
		return validator.validate(dto).stream()
				.map(v -> v.getPropertyPath().toString())
				.collect(Collectors.toSet());
	}

	@Nested
	@DisplayName("CriarUsuarioRequest")
	class CriarUsuario {

		@Test
		@DisplayName("deve aceitar dados válidos")
		void deveAceitarValido() {
			assertThat(camposInvalidos(new CriarUsuarioRequest("maria.silva_1", "senha-de-teste"))).isEmpty();
		}

		@ParameterizedTest
		@ValueSource(strings = { "", "ab", "nome com espaço", "maria<script>", "../admin", "abcdefghijklmnopqrstuvwxyz12345" })
		@DisplayName("deve recusar username vazio, curto, longo ou com caracteres não permitidos")
		void deveRecusarUsername(String username) {
			assertThat(camposInvalidos(new CriarUsuarioRequest(username, "senha-de-teste"))).containsExactly("username");
		}

		@Test
		@DisplayName("deve recusar senha com menos de 8 caracteres")
		void deveRecusarSenhaCurta() {
			assertThat(camposInvalidos(new CriarUsuarioRequest("maria", "1234567"))).containsExactly("senha");
		}

		@Test
		@DisplayName("deve recusar senha acima de 72 caracteres (limite do BCrypt)")
		void deveRecusarSenhaLonga() {
			assertThat(camposInvalidos(new CriarUsuarioRequest("maria", "a".repeat(73)))).containsExactly("senha");
		}
	}

	@Nested
	@DisplayName("CriarRecadoRequest")
	class CriarRecado {

		@Test
		@DisplayName("deve aceitar recado com até 280 caracteres")
		void deveAceitarLimite() {
			assertThat(camposInvalidos(new CriarRecadoRequest("a".repeat(280)))).isEmpty();
		}

		@ParameterizedTest
		@ValueSource(strings = { "", "   " })
		@DisplayName("deve recusar recado vazio ou só com espaços")
		void deveRecusarVazio(String conteudo) {
			assertThat(camposInvalidos(new CriarRecadoRequest(conteudo))).containsExactly("conteudo");
		}

		@Test
		@DisplayName("deve recusar recado com mais de 280 caracteres")
		void deveRecusarLongo() {
			assertThat(camposInvalidos(new CriarRecadoRequest("a".repeat(281)))).containsExactly("conteudo");
		}

		@Test
		@DisplayName("deve recusar recado com caractere nulo (U+0000) e aceitar quebras de linha")
		void deveRecusarCaractereNulo() {
			assertThat(camposInvalidos(new CriarRecadoRequest("abc\u0000def"))).containsExactly("conteudo");
			assertThat(camposInvalidos(new CriarRecadoRequest("linha 1\nlinha 2"))).isEmpty();
		}
	}

	@Nested
	@DisplayName("LoginRequest")
	class Login {

		@Test
		@DisplayName("deve recusar campos em branco")
		void deveRecusarEmBranco() {
			assertThat(camposInvalidos(new LoginRequest(" ", ""))).containsExactlyInAnyOrder("username", "senha");
		}

		@Test
		@DisplayName("deve recusar username com caractere nulo (U+0000)")
		void deveRecusarCaractereNulo() {
			assertThat(camposInvalidos(new LoginRequest("maria\u0000", "senha"))).containsExactly("username");
		}
	}
}
