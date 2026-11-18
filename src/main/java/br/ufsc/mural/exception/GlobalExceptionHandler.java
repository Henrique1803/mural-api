package br.ufsc.mural.exception;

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

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ProblemDetail dadosInvalidos(MethodArgumentNotValidException e) {
		ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Dados inválidos");
		problema.setProperty("campos", e.getBindingResult().getFieldErrors().stream()
				.map(erro -> erro.getField()).distinct().toList());
		return problema;
	}
}
