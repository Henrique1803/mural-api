package br.ufsc.mural.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import br.ufsc.mural.entity.Recado;

public interface RecadoRepository extends JpaRepository<Recado, Long> {

	Page<Recado> findAllByOrderByCriadoEmDesc(Pageable pageable);
}
