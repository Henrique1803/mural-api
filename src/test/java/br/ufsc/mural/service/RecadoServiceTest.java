package br.ufsc.mural.service;

import static br.ufsc.mural.support.Fixtures.admin;
import static br.ufsc.mural.support.Fixtures.basico;
import static br.ufsc.mural.support.Fixtures.recado;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import br.ufsc.mural.dto.CriarRecadoRequest;
import br.ufsc.mural.entity.Recado;
import br.ufsc.mural.entity.Usuario;
import br.ufsc.mural.repository.RecadoRepository;

@ExtendWith(MockitoExtension.class)
@DisplayName("RecadoService")
class RecadoServiceTest {

	@Mock
	private RecadoRepository recadoRepository;

	@InjectMocks
	private RecadoService recadoService;

	@Nested
	@DisplayName("criar")
	class Criar {

		@Test
		@DisplayName("deve associar o recado ao autor autenticado")
		void deveAssociarAoAutor() {
			Usuario autora = basico("maria");
			when(recadoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

			Recado criado = recadoService.criar(new CriarRecadoRequest("Olá, mural!"), autora);

			assertThat(criado.getAutor()).isSameAs(autora);
			assertThat(criado.getConteudo()).isEqualTo("Olá, mural!");
		}
	}

	@Nested
	@DisplayName("excluir (autorização por objeto)")
	class Excluir {

		@Test
		@DisplayName("deve permitir que o autor exclua o próprio recado")
		void autorPodeExcluir() {
			Usuario autora = basico("maria");
			Recado recado = recado(1L, autora, "olá");
			when(recadoRepository.findById(1L)).thenReturn(Optional.of(recado));

			assertThat(recadoService.excluir(1L, autora)).isTrue();
			verify(recadoRepository).delete(recado);
		}

		@Test
		@DisplayName("deve impedir que outro usuário exclua recado alheio (BOLA, Broken Object Level Authorization)")
		void outroUsuarioNaoPodeExcluir() {
			when(recadoRepository.findById(1L)).thenReturn(Optional.of(recado(1L, basico("maria"), "olá")));

			assertThat(recadoService.excluir(1L, basico("bob"))).isFalse();
			verify(recadoRepository, never()).delete(any());
		}

		@Test
		@DisplayName("deve permitir que ADMIN exclua qualquer recado")
		void adminPodeExcluir() {
			Recado recado = recado(1L, basico("maria"), "olá");
			when(recadoRepository.findById(1L)).thenReturn(Optional.of(recado));

			assertThat(recadoService.excluir(1L, admin())).isTrue();
			verify(recadoRepository).delete(recado);
		}

		@Test
		@DisplayName("deve retornar falso para recado inexistente, igual ao caso sem permissão")
		void inexistenteRetornaFalso() {
			when(recadoRepository.findById(99L)).thenReturn(Optional.empty());

			assertThat(recadoService.excluir(99L, admin())).isFalse();
			verify(recadoRepository, never()).delete(any());
		}
	}

	@Nested
	@DisplayName("listar")
	class Listar {

		@Test
		@DisplayName("deve limitar o tamanho da página e corrigir página negativa")
		void deveLimitarPaginacao() {
			when(recadoRepository.findAllByOrderByCriadoEmDesc(any())).thenReturn(Page.empty());

			recadoService.listar(-3, 10_000);

			ArgumentCaptor<PageRequest> pagina = ArgumentCaptor.forClass(PageRequest.class);
			verify(recadoRepository).findAllByOrderByCriadoEmDesc(pagina.capture());
			assertThat(pagina.getValue().getPageNumber()).isZero();
			assertThat(pagina.getValue().getPageSize()).isEqualTo(RecadoService.TAMANHO_MAXIMO_PAGINA);
		}

		@Test
		@DisplayName("deve usar pelo menos 1 item por página")
		void deveUsarTamanhoMinimo() {
			when(recadoRepository.findAllByOrderByCriadoEmDesc(any())).thenReturn(Page.empty());

			recadoService.listar(2, 0);

			verify(recadoRepository).findAllByOrderByCriadoEmDesc(PageRequest.of(2, 1));
		}
	}
}
