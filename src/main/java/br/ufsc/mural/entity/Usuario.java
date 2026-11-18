package br.ufsc.mural.entity;

import java.util.Set;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tb_usuario")
@Getter
@Setter
public class Usuario {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "usuario_id")
	private UUID usuarioId;

	@Column(unique = true, nullable = false, length = 30)
	private String username;

	@Column(nullable = false)
	private String senhaHash;

	@ManyToMany(fetch = FetchType.EAGER)
	@JoinTable(
			name = "tb_usuario_role",
			joinColumns = @JoinColumn(name = "usuario_id"),
			inverseJoinColumns = @JoinColumn(name = "role_id"))
	private Set<Role> roles;

	public boolean isAdmin() {
		return roles != null && roles.stream()
				.anyMatch(r -> Role.Valor.ADMIN.name().equalsIgnoreCase(r.getName()));
	}
}
