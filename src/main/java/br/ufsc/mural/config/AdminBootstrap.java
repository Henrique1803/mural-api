package br.ufsc.mural.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import br.ufsc.mural.entity.Role;
import br.ufsc.mural.service.UsuarioService;

/**
 * Cria o administrador inicial a partir de variáveis de ambiente (ADMIN_USERNAME / ADMIN_PASSWORD).
 * Não existe credencial padrão no código: sem as variáveis, nenhum administrador é criado.
 */
@Component
public class AdminBootstrap implements CommandLineRunner {

	private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

	private final UsuarioService usuarioService;
	private final String username;
	private final String senha;

	public AdminBootstrap(UsuarioService usuarioService,
			@Value("${mural.admin.username}") String username,
			@Value("${mural.admin.password}") String senha) {
		this.usuarioService = usuarioService;
		this.username = username;
		this.senha = senha;
	}

	@Override
	public void run(String... args) {
		if (username.isBlank() || senha.isBlank()) {
			log.info("ADMIN_USERNAME/ADMIN_PASSWORD não definidos; administrador inicial não será criado");
			return;
		}
		if (usuarioService.buscarPorUsername(username).isPresent()) {
			log.info("Administrador inicial já existe");
			return;
		}
		usuarioService.criarComRole(username, senha, Role.Valor.ADMIN);
		log.info("Administrador inicial criado");
	}
}
