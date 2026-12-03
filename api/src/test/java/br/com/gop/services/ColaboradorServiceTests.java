package br.com.gop.services;

import br.com.gop.models.Colaborador;
import br.com.gop.models.ColaboradorRequest;
import br.com.gop.models.ColaboradorResponse;
import br.com.gop.models.Empresa;
import br.com.gop.repositories.ColaboradorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ColaboradorServiceTests {

	@Mock
	private EmpresaService empresaService;
	@Mock
	private EquipamentoService equipamentoService;
	@Mock
	private ColaboradorRepository colaboradorRepository;
	@Mock
	private AuditoriaService auditoriaService;

	private ColaboradorService service;

	@BeforeEach
	void setup() {
		service = new ColaboradorService(empresaService, equipamentoService, colaboradorRepository, auditoriaService);
	}

	@Test
	void permiteCriarColaboradorSemLutocarParaServicosSemGps() {
		Empresa empresa = new Empresa();
		empresa.setId(1L);
		empresa.setAtivo(true);
		when(empresaService.buscarEntidade(1L)).thenReturn(empresa);
		when(colaboradorRepository.existsByEmpresaIdAndMatriculaIgnoreCase(1L, "MAT-PAP-01")).thenReturn(false);
		when(colaboradorRepository.save(any(Colaborador.class))).thenAnswer(inv -> {
			Colaborador c = inv.getArgument(0);
			c.setId(12L);
			return c;
		});

		ColaboradorResponse criado = service.criar(1L, new ColaboradorRequest("Ana Higienização", "mat-pap-01", null, true));

		assertThat(criado.id()).isEqualTo(12L);
		assertThat(criado.matricula()).isEqualTo("MAT-PAP-01");
		assertThat(criado.equipamentoId()).isNull();
		assertThat(criado.equipamentoCodigo()).isNull();
		verifyNoInteractions(equipamentoService);
		verify(auditoriaService).registrar(eq(empresa), eq("COLABORADOR_CRIADO"), eq("Colaborador"), eq(12L), any());
	}
}
