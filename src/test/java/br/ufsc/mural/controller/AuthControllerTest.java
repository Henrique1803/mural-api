package br.ufsc.mural.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.ufsc.mural.config.SecurityConfig;
import br.ufsc.mural.dto.LoginResponse;
import br.ufsc.mural.service.AuthService;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
@DisplayName("AuthController (camada web + segurança)")
class AuthControllerTest {

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private AuthService authService;

	@MockitoBean
	private JwtDecoder jwtDecoder;

	@Test
	@DisplayName("POST /login deve ser público e devolver o token")
	void loginPublico() throws Exception {
		when(authService.login(any())).thenReturn(new LoginResponse("token-simulado", 300));

		mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"maria\",\"senha\":\"senha-de-teste\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").value("token-simulado"))
				.andExpect(jsonPath("$.expiresIn").value(300));
	}

	@Test
	@DisplayName("POST /login com credenciais inválidas deve retornar 401 genérico, sem detalhes internos")
	void loginInvalido() throws Exception {
		when(authService.login(any())).thenThrow(new BadCredentialsException("Credenciais inválidas"));

		mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"maria\",\"senha\":\"errada\"}"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("Credenciais inválidas"))
				.andExpect(content().string(not(containsString("Exception"))));
	}

	@Test
	@DisplayName("POST /login com campos em branco deve retornar 400 sem consultar o serviço")
	void loginEmBranco() throws Exception {
		mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"\",\"senha\":\"\"}"))
				.andExpect(status().isBadRequest());
		verify(authService, never()).login(any());
	}
}
