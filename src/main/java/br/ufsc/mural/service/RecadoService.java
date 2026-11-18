package br.ufsc.mural.service;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.ufsc.mural.dto.CriarRecadoRequest;
import br.ufsc.mural.entity.Recado;
import br.ufsc.mural.entity.Usuario;
import br.ufsc.mural.repository.RecadoRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RecadoService {

	static final int TAMANHO_MAXIMO_PAGINA = 50;

	private final RecadoRepository recadoRepository;

	@Transactional
	public Recado criar(CriarRecadoRequest request, Usuario autor) {
		Recado recado = new Recado();
		recado.setAutor(autor);
		recado.setConteudo(request.conteudo());
		return recadoRepository.save(recado);
	}

	@Transactional(readOnly = true)
	public Page<Recado> listar(int pagina, int tamanho) {
		int paginaValida = Math.max(pagina, 0);
		int tamanhoValido = Math.min(Math.max(tamanho, 1), TAMANHO_MAXIMO_PAGINA);
		return recadoRepository.findAllByOrderByCriadoEmDesc(PageRequest.of(paginaValida, tamanhoValido));
	}

	@Transactional(readOnly = true)
	public Optional<Recado> buscar(Long id) {
		return recadoRepository.findById(id);
	}

	/**
	 * Remove o recado somente se o solicitante for o autor ou ADMIN (autorização por objeto, no backend).
	 *
	 * @return false quando o recado não existe ou o solicitante não pode removê-lo; os dois casos
	 *         recebem a mesma resposta para não revelar a existência de recados de terceiros.
	 */
	@Transactional
	public boolean excluir(Long id, Usuario solicitante) {
		return recadoRepository.findById(id)
				.filter(r -> solicitante.isAdmin()
						|| r.getAutor().getUsuarioId().equals(solicitante.getUsuarioId()))
				.map(r -> {
					recadoRepository.delete(r);
					return true;
				})
				.orElse(false);
	}
}
