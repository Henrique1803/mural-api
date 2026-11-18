package br.ufsc.mural.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** O username é usado em consulta ao PostgreSQL, que não aceita o caractere nulo (U+0000). */
public record LoginRequest(@NotBlank @Pattern(regexp = "[^\\x00]*") String username, @NotBlank String senha) {
}
