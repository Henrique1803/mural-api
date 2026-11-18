package br.ufsc.mural.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import br.ufsc.mural.dto.CriarRecadoRequest;
import br.ufsc.mural.dto.RecadoResponse;
import br.ufsc.mural.entity.Usuario;
import br.ufsc.mural.service.RecadoService;
import br.ufsc.mural.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/recados")
@RequiredArgsConstructor
public class RecadoController {

	private final RecadoService recadoService;
	private final UsuarioService usuarioService;

	@GetMapping
	public List<RecadoResponse> listar(@RequestParam(defaultValue = "0") int pagina,
			@RequestParam(defaultValue = "20") int tamanho) {
		return recadoService.listar(pagina, tamanho).map(RecadoResponse::de).getContent();
	}

	@GetMapping("/{id}")
	public RecadoResponse buscar(@PathVariable Long id) {
		return recadoService.buscar(id).map(RecadoResponse::de)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	@PostMapping
	public ResponseEntity<RecadoResponse> criar(@Valid @RequestBody CriarRecadoRequest request,
			JwtAuthenticationToken token) {
		Usuario autor = usuarioAutenticado(token);
		return ResponseEntity.status(HttpStatus.CREATED).body(RecadoResponse.de(recadoService.criar(request, autor)));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> excluir(@PathVariable Long id, JwtAuthenticationToken token) {
		Usuario solicitante = usuarioAutenticado(token);
		return recadoService.excluir(id, solicitante)
				? ResponseEntity.noContent().build()
				: ResponseEntity.notFound().build();
	}

	private Usuario usuarioAutenticado(JwtAuthenticationToken token) {
		try {
			return usuarioService.buscarPorId(UUID.fromString(token.getName()))
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		}
	}
}
