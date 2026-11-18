package br.ufsc.mural.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import br.ufsc.mural.entity.Recado;
import br.ufsc.mural.entity.Role;
import br.ufsc.mural.entity.Usuario;
import br.ufsc.mural.repository.RecadoRepository;

/** Testes da regra de autorização por objeto na exclusão de recados (prevenção de BOLA/IDOR). */
@ExtendWith(MockitoExtension.class)
class RecadoServiceTest {

	@Mock
	private RecadoRepository recadoRepository;

	@InjectMocks
	private RecadoService recadoService;

	private static Usuario usuario(Role.Valor valor) {
		Role role = new Role();
		role.setName(valor.name());
		Usuario u = new Usuario();
		u.setUsuarioId(UUID.randomUUID());
		u.setUsername("u-" + u.getUsuarioId());
		u.setRoles(Set.of(role));
		return u;
	}

	private static Recado recadoDe(Usuario autor) {
		Recado r = new Recado();
		r.setRecadoId(1L);
		r.setAutor(autor);
		r.setConteudo("olá");
		return r;
	}

	@Test
	void autorPodeExcluirProprioRecado() {
		Usuario autor = usuario(Role.Valor.BASIC);
		Recado recado = recadoDe(autor);
		when(recadoRepository.findById(1L)).thenReturn(Optional.of(recado));

		assertThat(recadoService.excluir(1L, autor)).isTrue();
		verify(recadoRepository).delete(recado);
	}

	@Test
	void outroUsuarioNaoPodeExcluirRecadoAlheio() {
		Usuario autor = usuario(Role.Valor.BASIC);
		Usuario outro = usuario(Role.Valor.BASIC);
		when(recadoRepository.findById(1L)).thenReturn(Optional.of(recadoDe(autor)));

		assertThat(recadoService.excluir(1L, outro)).isFalse();
		verify(recadoRepository, never()).delete(any());
	}

	@Test
	void adminPodeExcluirQualquerRecado() {
		Usuario autor = usuario(Role.Valor.BASIC);
		Usuario admin = usuario(Role.Valor.ADMIN);
		Recado recado = recadoDe(autor);
		when(recadoRepository.findById(1L)).thenReturn(Optional.of(recado));

		assertThat(recadoService.excluir(1L, admin)).isTrue();
		verify(recadoRepository).delete(recado);
	}

	@Test
	void recadoInexistenteRetornaFalso() {
		when(recadoRepository.findById(99L)).thenReturn(Optional.empty());

		assertThat(recadoService.excluir(99L, usuario(Role.Valor.ADMIN))).isFalse();
	}

	@Test
	void tamanhoDePaginaELimitado() {
		when(recadoRepository.findAllByOrderByCriadoEmDesc(any())).thenReturn(org.springframework.data.domain.Page.empty());

		recadoService.listar(-3, 10_000);

		verify(recadoRepository).findAllByOrderByCriadoEmDesc(PageRequest.of(0, RecadoService.TAMANHO_MAXIMO_PAGINA));
	}
}
