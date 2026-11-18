package br.ufsc.mural.entity;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tb_recado")
@Getter
@Setter
public class Recado {

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE)
	@Column(name = "recado_id")
	private Long recadoId;

	@ManyToOne(optional = false)
	@JoinColumn(name = "autor_id")
	private Usuario autor;

	@Column(nullable = false, length = 280)
	private String conteudo;

	@CreationTimestamp
	private Instant criadoEm;
}
