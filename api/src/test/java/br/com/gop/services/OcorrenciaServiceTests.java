package br.com.gop.services;

import br.com.gop.models.Empresa;
import br.com.gop.models.Escala;
import br.com.gop.models.Ocorrencia;
import br.com.gop.models.StatusOcorrencia;
import br.com.gop.models.TipoOcorrencia;
import br.com.gop.models.TrechoExecucao;
import br.com.gop.repositories.OcorrenciaRepository;
import br.com.gop.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OcorrenciaServiceTests {

	@Mock
	private EmpresaService empresaService;

	@Mock
	private UsuarioRepository usuarioRepository;

	@Mock
	private OcorrenciaRepository ocorrenciaRepository;

	@Mock
	private AuditoriaService auditoriaService;

	@Mock
	private MapaOperacionalService mapaOperacionalService;

	@Mock
	private EvidenciaArquivoService evidenciaArquivoService;

	private OcorrenciaService service;

	@BeforeEach
	void configurar() {
		service = new OcorrenciaService(
			empresaService,
			usuarioRepository,
			ocorrenciaRepository,
			auditoriaService,
			mapaOperacionalService,
			evidenciaArquivoService
		);
	}

	@Test
	void resolveAutomaticamenteOcorrenciaQuandoSequenciaRegularizadaAposVoltarParaTrecho1() {
		Empresa empresa = empresa(1L);
		Ocorrencia ocorrenciaTrecho3 = ocorrenciaAberta(100L, empresa, 10L, 503L, 3);

		when(ocorrenciaRepository.findByEscalaIdAndTipoAndStatus(
			10L,
			TipoOcorrencia.ORDEM_PLANO_VIOLADA,
			StatusOcorrencia.ABERTA
		)).thenReturn(List.of(ocorrenciaTrecho3));

		// Após concluir 2 -> 3 -> 1 em plano de 4 trechos, a primeira ordem pendente passa a ser 4
		service.resolverAutomaticamenteOrdemViolada(10L, 4);

		assertThat(ocorrenciaTrecho3.getStatus()).isEqualTo(StatusOcorrencia.RESOLVIDA);
		assertThat(ocorrenciaTrecho3.getResolvidaEm()).isNotNull();
		assertThat(ocorrenciaTrecho3.getObservacaoResolucao()).isEqualTo("Ordem do plano regularizada automaticamente");
		verify(ocorrenciaRepository).save(ocorrenciaTrecho3);
		verify(auditoriaService).registrar(
			eq(empresa),
			eq("OCORRENCIA_ORDEM_VIOLADA_RESOLVIDA_AUTO"),
			eq("Ocorrencia"),
			eq(100L),
			any()
		);
	}

	@Test
	void mantemAbertaOcorrenciaQueAindaTemTrechoAnteriorPendente() {
		Empresa empresa = empresa(1L);
		Ocorrencia ocorrenciaTrecho3 = ocorrenciaAberta(100L, empresa, 10L, 503L, 3);
		Ocorrencia ocorrenciaTrecho5 = ocorrenciaAberta(101L, empresa, 10L, 505L, 5);

		when(ocorrenciaRepository.findByEscalaIdAndTipoAndStatus(
			10L,
			TipoOcorrencia.ORDEM_PLANO_VIOLADA,
			StatusOcorrencia.ABERTA
		)).thenReturn(List.of(ocorrenciaTrecho3, ocorrenciaTrecho5));

		// Em plano de 5 trechos (2 -> 3 -> 5 -> 1), trecho 4 ainda está pendente:
		// trecho 3 foi regularizado (3 < 4), trecho 5 continua pendente (5 > 4)
		service.resolverAutomaticamenteOrdemViolada(10L, 4);

		assertThat(ocorrenciaTrecho3.getStatus()).isEqualTo(StatusOcorrencia.RESOLVIDA);
		assertThat(ocorrenciaTrecho5.getStatus()).isEqualTo(StatusOcorrencia.ABERTA);
		verify(ocorrenciaRepository).save(ocorrenciaTrecho3);
		verify(ocorrenciaRepository, never()).save(ocorrenciaTrecho5);
	}

	@Test
	void resolveTodasAsOcorrenciasAbertasQuandoNaoHaMaisTrechosPendentes() {
		Empresa empresa = empresa(1L);
		Ocorrencia ocorrenciaTrecho3 = ocorrenciaAberta(100L, empresa, 10L, 503L, 3);
		Ocorrencia ocorrenciaTrecho4 = ocorrenciaAberta(101L, empresa, 10L, 504L, 4);

		when(ocorrenciaRepository.findByEscalaIdAndTipoAndStatus(
			10L,
			TipoOcorrencia.ORDEM_PLANO_VIOLADA,
			StatusOcorrencia.ABERTA
		)).thenReturn(List.of(ocorrenciaTrecho3, ocorrenciaTrecho4));

		service.resolverAutomaticamenteOrdemViolada(10L, null);

		assertThat(ocorrenciaTrecho3.getStatus()).isEqualTo(StatusOcorrencia.RESOLVIDA);
		assertThat(ocorrenciaTrecho4.getStatus()).isEqualTo(StatusOcorrencia.RESOLVIDA);
		verify(ocorrenciaRepository).save(ocorrenciaTrecho3);
		verify(ocorrenciaRepository).save(ocorrenciaTrecho4);
	}

	private Empresa empresa(Long id) {
		Empresa empresa = new Empresa();
		empresa.setId(id);
		empresa.setCodigo("EMP");
		empresa.setNome("Empresa Teste");
		empresa.setAtivo(true);
		return empresa;
	}

	private Ocorrencia ocorrenciaAberta(Long id, Empresa empresa, Long escalaId, Long trechoExecucaoId, int ordem) {
		Escala escala = new Escala();
		escala.setId(escalaId);
		escala.setEmpresa(empresa);

		TrechoExecucao trechoExecucao = new TrechoExecucao();
		trechoExecucao.setId(trechoExecucaoId);
		trechoExecucao.setEscala(escala);
		trechoExecucao.setOrdem(ordem);

		Ocorrencia ocorrencia = new Ocorrencia();
		ocorrencia.setId(id);
		ocorrencia.setEmpresa(empresa);
		ocorrencia.setEscala(escala);
		ocorrencia.setTrechoExecucao(trechoExecucao);
		ocorrencia.setTipo(TipoOcorrencia.ORDEM_PLANO_VIOLADA);
		ocorrencia.setStatus(StatusOcorrencia.ABERTA);
		return ocorrencia;
	}
}
