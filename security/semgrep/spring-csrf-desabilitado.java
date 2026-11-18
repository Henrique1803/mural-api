// Casos de teste da regra spring-csrf-desabilitado (executados com: semgrep --test security/semgrep).
// Não é código da aplicação: o diretório security/semgrep fica fora da varredura de SAST.
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;

class CasosCsrf {

	void formaAntiga(HttpSecurity http) throws Exception {
		// ruleid: spring-csrf-desabilitado
		http.csrf().disable();
	}

	void lambda(HttpSecurity http) throws Exception {
		// ruleid: spring-csrf-desabilitado
		http.csrf(csrf -> csrf.disable());
	}

	void referenciaDeMetodo(HttpSecurity http) throws Exception {
		// ruleid: spring-csrf-desabilitado
		http.csrf(AbstractHttpConfigurer::disable);
	}

	void csrfAtivo(HttpSecurity http) throws Exception {
		// ok: spring-csrf-desabilitado
		http.csrf(csrf -> csrf.ignoringRequestMatchers("/webhook"));
	}
}
