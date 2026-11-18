package br.ufsc.mural.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * O PostgreSQL não armazena o caractere nulo (U+0000) em colunas de texto. Recusá-lo na validação
 * devolve 400 ao cliente, em vez de deixar o banco rejeitar a gravação.
 */
public record CriarRecadoRequest(@NotBlank @Size(max = 280) @Pattern(regexp = "[^\\x00]*") String conteudo) {
}
