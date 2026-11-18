package br.ufsc.mural.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.ufsc.mural.dto.CriarUsuarioRequest;
import br.ufsc.mural.dto.UsuarioResponse;
import br.ufsc.mural.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/usuarios")
@RequiredArgsConstructor
public class UsuarioController {

	private final UsuarioService usuarioService;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public UsuarioResponse cadastrar(@Valid @RequestBody CriarUsuarioRequest request) {
		return UsuarioResponse.de(usuarioService.criar(request));
	}

	@GetMapping
	@PreAuthorize("hasAuthority('SCOPE_ADMIN')")
	public List<UsuarioResponse> listar() {
		return usuarioService.listarTodos().stream().map(UsuarioResponse::de).toList();
	}
}
