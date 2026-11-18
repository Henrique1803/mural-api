package br.ufsc.mural.exception;

public class UsuarioJaExisteException extends RuntimeException {

	public UsuarioJaExisteException() {
		super("Nome de usuário já cadastrado");
	}
}
