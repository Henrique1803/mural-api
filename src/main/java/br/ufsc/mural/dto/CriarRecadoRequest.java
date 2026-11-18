package br.ufsc.mural.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CriarRecadoRequest(@NotBlank @Size(max = 280) String conteudo) {
}
