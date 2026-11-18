package br.ufsc.mural.dto;

import java.time.Instant;

import br.ufsc.mural.entity.Recado;

public record RecadoResponse(Long id, String autor, String conteudo, Instant criadoEm) {

	public static RecadoResponse de(Recado recado) {
		return new RecadoResponse(recado.getRecadoId(), recado.getAutor().getUsername(),
				recado.getConteudo(), recado.getCriadoEm());
	}
}
