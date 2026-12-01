package br.com.gop.services;

import br.com.gop.security.UsuarioTokenPrincipal;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OcorrenciaEscopoTests {

	@Test
	void supervisorComumSoVeAPropriaEscala() {
		assertThat(OcorrenciaService.restringeAoProprioSupervisor(principal(
			List.of("USUARIO_EMPRESA"),
			List.of()
		))).isTrue();
	}

	@Test
	void adminEQuemGerenciaUsuariosEnxergamAOperacaoInteira() {
		assertThat(OcorrenciaService.restringeAoProprioSupervisor(principal(
			List.of("ADMIN_EMPRESA"),
			List.of()
		))).isFalse();
		assertThat(OcorrenciaService.restringeAoProprioSupervisor(principal(
			List.of("USUARIO_EMPRESA"),
			List.of("EMPRESA_USUARIO_GERENCIAR")
		))).isFalse();
	}

	private UsuarioTokenPrincipal principal(List<String> papeis, List<String> permissoes) {
		return new UsuarioTokenPrincipal(
			8L,
			1L,
			"Empresa",
			"EMP",
			"Supervisor",
			"supervisor@gop.local",
			papeis,
			permissoes,
			List.of()
		);
	}
}
