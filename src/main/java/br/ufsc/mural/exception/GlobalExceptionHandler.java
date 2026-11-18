package br.ufsc.mural.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Respostas de erro padronizadas, sem stack trace nem detalhes internos. */
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(BadCredentialsException.class)
	public ProblemDetail credenciaisInvalidas() {
		return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Credenciais inválidas");
	}

	@ExceptionHandler(UsuarioJaExisteException.class)
	public ProblemDetail usuarioJaExiste(UsuarioJaExisteException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
	}

	/**
	 * Violação de restrição do banco (ex.: username único) em requisições concorrentes que passaram pela
	 * verificação prévia da aplicação. Responde 409 genérico, sem expor nome de constraint ou SQL.
	 */
	@ExceptionHandler(DataIntegrityViolationException.class)
	public ProblemDetail conflitoDeDados() {
		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Conflito com dados existentes");
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ProblemDetail dadosInvalidos(MethodArgumentNotValidException e) {
		ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Dados inválidos");
		problema.setProperty("campos", e.getBindingResult().getFieldErrors().stream()
				.map(erro -> erro.getField()).distinct().toList());
		return problema;
	}
}
