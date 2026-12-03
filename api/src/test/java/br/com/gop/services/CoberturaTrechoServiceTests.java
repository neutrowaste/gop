package br.com.gop.services;

import br.com.gop.models.Colaborador;
import br.com.gop.models.Empresa;
import br.com.gop.models.Equipamento;
import br.com.gop.models.Escala;
import br.com.gop.models.PosicaoGps;
import br.com.gop.models.Setor;
import br.com.gop.models.StatusEscala;
import br.com.gop.models.StatusTrecho;
import br.com.gop.models.Trecho;
import br.com.gop.models.TrechoExecucao;
import br.com.gop.models.Turno;
import br.com.gop.models.Usuario;
import br.com.gop.repositories.EscalaRepository;
import br.com.gop.repositories.SnapTrechoProjecao;
import br.com.gop.repositories.TrechoExecucaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Regras puras do motor de Varrição (RN-001): faixas início/meio/fim,
 * limiar de cobertura, condição de EXECUTADO e validação de ordem do plano.
 */
@ExtendWith(MockitoExtension.class)
class CoberturaTrechoServiceTests {

	@Mock
	private ParametroEmpresaService parametroEmpresaService;

	@Mock
	private EscalaRepository escalaRepository;

	@Mock
	private TrechoExecucaoRepository trechoExecucaoRepository;

	@Mock
	private OcorrenciaService ocorrenciaService;

	private CoberturaTrechoService service;

	@BeforeEach
	void configurar() {
		service = new CoberturaTrechoService(
			parametroEmpresaService,
			escalaRepository,
			trechoExecucaoRepository,
			ocorrenciaService
		);
	}

	@Test
	void naoProcessaQuandoNaoHaEscalaPublicadaParaODia() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		Equipamento equipamento = equipamentoDa(escala);
		PosicaoGps posicao = posicao();

		when(escalaRepository.findPublicadasDoAtivoNoDia(
			eq(1L), eq(equipamento.getId()), any(), eq(StatusEscala.PUBLICADA)
		)).thenReturn(List.of());

		boolean processado = service.processar(1L, empresa, equipamento, posicao);

		assertThat(processado).isFalse();
		assertThat(posicao.isValido()).isFalse();
		verifyNoSnapAttempt();
	}

	@Test
	void marcaPosicaoInvalidaQuandoForaDoBufferDoPlano() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		Equipamento equipamento = equipamentoDa(escala);
		PosicaoGps posicao = posicao();

		when(escalaRepository.findPublicadasDoAtivoNoDia(
			eq(1L), eq(equipamento.getId()), any(), eq(StatusEscala.PUBLICADA)
		)).thenReturn(List.of(escala));
		when(parametroEmpresaService.snapBufferMetros(1L)).thenReturn(25.0);
		when(trechoExecucaoRepository.encontrarTrechoMaisProximo(eq(10L), anyDouble(), anyDouble(), eq(25.0)))
			.thenReturn(Optional.empty());

		boolean processado = service.processar(1L, empresa, equipamento, posicao);

		assertThat(processado).isTrue();
		assertThat(posicao.isValido()).isFalse();
	}

	@Test
	void marcaTrechoComoExecutadoAoCobrirAsTresFaixasEAtingirLimiar() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		TrechoExecucao execucao = trechoExecucao(500L, escala, trecho(100L, "T-01"), 1);

		configurarEscalaEParametros(empresa, escala, 25.0, 80.0);

		processarPonto(escala, execucao, 0.10); // início
		processarPonto(escala, execucao, 0.50); // meio
		processarPonto(escala, execucao, 0.95); // fim, percentual final 95% >= 80%

		assertThat(execucao.getStatus()).isEqualTo(StatusTrecho.EXECUTADO);
		assertThat(execucao.getQuantidadePosicoesValidas()).isEqualTo(3);
		assertThat(execucao.isTevePosicaoInicio()).isTrue();
		assertThat(execucao.isTevePosicaoMeio()).isTrue();
		assertThat(execucao.isTevePosicaoFim()).isTrue();
	}

	@Test
	void naoConcluiTrechoQuandoFaltaUmaDasTresFaixas() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		TrechoExecucao execucao = trechoExecucao(500L, escala, trecho(100L, "T-01"), 1);

		configurarEscalaEParametros(empresa, escala, 25.0, 80.0);

		processarPonto(escala, execucao, 0.05); // início
		processarPonto(escala, execucao, 0.95); // fim — faltou a faixa do meio

		assertThat(execucao.getStatus()).isNotEqualTo(StatusTrecho.EXECUTADO);
		assertThat(execucao.isTevePosicaoMeio()).isFalse();
	}

	@Test
	void naoConcluiTrechoQuandoPercentualNaoAtingeOLimiarConfigurado() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		TrechoExecucao execucao = trechoExecucao(500L, escala, trecho(100L, "T-01"), 1);

		configurarEscalaEParametros(empresa, escala, 25.0, 80.0);

		processarPonto(escala, execucao, 0.10);
		processarPonto(escala, execucao, 0.40);
		processarPonto(escala, execucao, 0.60); // cobre as 3 faixas mas percentual máximo é só 60%

		assertThat(execucao.getStatus()).isNotEqualTo(StatusTrecho.EXECUTADO);
	}

	@Test
	void naoCriaOcorrenciaQuandoConclusaoRespeitaOrdemCrescente() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		TrechoExecucao t1 = trechoExecucao(499L, escala, trecho(99L, "T-01"), 1);
		TrechoExecucao t2 = trechoExecucao(500L, escala, trecho(100L, "T-02"), 2);
		TrechoExecucao t3 = trechoExecucao(501L, escala, trecho(101L, "T-03"), 3);
		TrechoExecucao t4 = trechoExecucao(502L, escala, trecho(102L, "T-04"), 4);

		configurarEscalaEParametros(empresa, escala, 25.0, 80.0);
		when(trechoExecucaoRepository.findByEscalaIdAndAtivoTrueOrderByOrdemAsc(10L))
			.thenReturn(List.of(t1, t2, t3, t4));

		concluirTrecho(escala, t1);
		concluirTrecho(escala, t2);
		concluirTrecho(escala, t3);
		concluirTrecho(escala, t4);

		assertThat(t4.getStatus()).isEqualTo(StatusTrecho.EXECUTADO);
		verify(ocorrenciaService, never()).criarOrdemViolada(any(), any(), any(), any());
	}

	@Test
	void naoCriaOcorrenciaQuandoEntraEmPossivelViolacaoERetornaAOrdemNormal() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		TrechoExecucao t1 = trechoExecucao(499L, escala, trecho(99L, "T-01"), 1);
		TrechoExecucao t2 = trechoExecucao(500L, escala, trecho(100L, "T-02"), 2);
		TrechoExecucao t3 = trechoExecucao(501L, escala, trecho(101L, "T-03"), 3);
		TrechoExecucao t4 = trechoExecucao(502L, escala, trecho(102L, "T-04"), 4);

		configurarEscalaEParametros(empresa, escala, 25.0, 80.0);
		when(trechoExecucaoRepository.findByEscalaIdAndAtivoTrueOrderByOrdemAsc(10L))
			.thenReturn(List.of(t1, t2, t3, t4));

		// Conclui trecho 2 primeiro -> entra em possível violação (sem ocorrência)
		concluirTrecho(escala, t2);
		assertThat(t2.getStatus()).isEqualTo(StatusTrecho.EXECUTADO);
		verify(ocorrenciaService, never()).criarOrdemViolada(any(), any(), any(), any());

		// Volta para o trecho 1 -> retorna à ordem normal (sem ocorrência)
		concluirTrecho(escala, t1);
		concluirTrecho(escala, t3);
		concluirTrecho(escala, t4);

		verify(ocorrenciaService, never()).criarOrdemViolada(any(), any(), any(), any());
	}

	@Test
	void criaOcorrenciaQuandoConcluiTrecho3AposComecarPeloTrecho2() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		TrechoExecucao t1 = trechoExecucao(499L, escala, trecho(99L, "T-01"), 1);
		TrechoExecucao t2 = trechoExecucao(500L, escala, trecho(100L, "T-02"), 2);
		TrechoExecucao t3 = trechoExecucao(501L, escala, trecho(101L, "T-03"), 3);
		TrechoExecucao t4 = trechoExecucao(502L, escala, trecho(102L, "T-04"), 4);

		configurarEscalaEParametros(empresa, escala, 25.0, 80.0);
		when(trechoExecucaoRepository.findByEscalaIdAndAtivoTrueOrderByOrdemAsc(10L))
			.thenReturn(List.of(t1, t2, t3, t4));

		// Conclui trecho 2 primeiro -> possível violação, ainda não gera ocorrência
		concluirTrecho(escala, t2);
		verify(ocorrenciaService, never()).criarOrdemViolada(any(), any(), any(), any());

		// Conclui trecho 3 sem fazer o 1 -> confirma violação e gera ocorrência
		concluirTrecho(escala, t3);
		assertThat(t3.getStatus()).isEqualTo(StatusTrecho.EXECUTADO);
		verify(ocorrenciaService).criarOrdemViolada(empresa, escala, equipamentoDa(escala), t3);
	}

	@Test
	void criaOcorrenciaQuandoExecutaPlanoDe3TrechosEmOrdemDecrescente() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		TrechoExecucao t1 = trechoExecucao(499L, escala, trecho(99L, "T-01"), 1);
		TrechoExecucao t2 = trechoExecucao(500L, escala, trecho(100L, "T-02"), 2);
		TrechoExecucao t3 = trechoExecucao(501L, escala, trecho(101L, "T-03"), 3);

		configurarEscalaEParametros(empresa, escala, 25.0, 80.0);
		when(trechoExecucaoRepository.findByEscalaIdAndAtivoTrueOrderByOrdemAsc(10L))
			.thenReturn(List.of(t1, t2, t3));

		// Começa pelo trecho 3 -> não é mais considerado correto; entra em possível violação
		concluirTrecho(escala, t3);
		verify(ocorrenciaService, never()).criarOrdemViolada(any(), any(), any(), any());

		// Continua em ordem decrescente pelo trecho 2 (sem ter feito o 1) -> gera ocorrência
		concluirTrecho(escala, t2);
		verify(ocorrenciaService).criarOrdemViolada(empresa, escala, equipamentoDa(escala), t2);
	}

	@Test
	void naoCriaOcorrenciaQuandoComecaPeloTrecho3ERetornaParaOrdemNormal() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		TrechoExecucao t1 = trechoExecucao(499L, escala, trecho(99L, "T-01"), 1);
		TrechoExecucao t2 = trechoExecucao(500L, escala, trecho(100L, "T-02"), 2);
		TrechoExecucao t3 = trechoExecucao(501L, escala, trecho(101L, "T-03"), 3);

		configurarEscalaEParametros(empresa, escala, 25.0, 80.0);
		when(trechoExecucaoRepository.findByEscalaIdAndAtivoTrueOrderByOrdemAsc(10L))
			.thenReturn(List.of(t1, t2, t3));

		concluirTrecho(escala, t3);
		concluirTrecho(escala, t1);
		concluirTrecho(escala, t2);

		verify(ocorrenciaService, never()).criarOrdemViolada(any(), any(), any(), any());
	}

	@Test
	void criaOcorrenciaQuandoRetomaPelo1MasContinuaPulandoTrecho2Pendente() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		TrechoExecucao t1 = trechoExecucao(499L, escala, trecho(99L, "T-01"), 1);
		TrechoExecucao t2 = trechoExecucao(500L, escala, trecho(100L, "T-02"), 2);
		TrechoExecucao t3 = trechoExecucao(501L, escala, trecho(101L, "T-03"), 3);
		TrechoExecucao t4 = trechoExecucao(502L, escala, trecho(102L, "T-04"), 4);

		configurarEscalaEParametros(empresa, escala, 25.0, 80.0);
		when(trechoExecucaoRepository.findByEscalaIdAndAtivoTrueOrderByOrdemAsc(10L))
			.thenReturn(List.of(t1, t2, t3, t4));

		concluirTrecho(escala, t3);
		concluirTrecho(escala, t1);
		verify(ocorrenciaService, never()).criarOrdemViolada(any(), any(), any(), any());

		// Ainda falta trecho 2 e trecho 3 já foi executado -> concluir trecho 4 confirma violação
		concluirTrecho(escala, t4);
		verify(ocorrenciaService).criarOrdemViolada(empresa, escala, equipamentoDa(escala), t4);
	}

	@Test
	void naoContaTrechoJustificadoComoPossivelViolacaoAnterior() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		TrechoExecucao t1 = trechoExecucao(499L, escala, trecho(99L, "T-01"), 1);
		TrechoExecucao t2 = trechoExecucao(500L, escala, trecho(100L, "T-02"), 2);
		t2.setStatus(StatusTrecho.JUSTIFICADO);
		TrechoExecucao t3 = trechoExecucao(501L, escala, trecho(101L, "T-03"), 3);
		TrechoExecucao t4 = trechoExecucao(502L, escala, trecho(102L, "T-04"), 4);

		configurarEscalaEParametros(empresa, escala, 25.0, 80.0);
		when(trechoExecucaoRepository.findByEscalaIdAndAtivoTrueOrderByOrdemAsc(10L))
			.thenReturn(List.of(t1, t2, t3, t4));

		// Trecho 2 foi justificado manualmente; concluir trecho 3 pulando 1 entra só em possível violação
		concluirTrecho(escala, t3);
		verify(ocorrenciaService, never()).criarOrdemViolada(any(), any(), any(), any());

		// Se o próximo também não for o 1 (trecho 4), confirma violação
		concluirTrecho(escala, t4);
		verify(ocorrenciaService).criarOrdemViolada(empresa, escala, equipamentoDa(escala), t4);
	}

	@Test
	void resolveAutomaticamenteOcorrenciaQuandoRetornaParaTrecho1AposViolacao() {
		Empresa empresa = empresa(1L);
		Escala escala = escala(10L, empresa, StatusEscala.PUBLICADA);
		TrechoExecucao t1 = trechoExecucao(499L, escala, trecho(99L, "T-01"), 1);
		TrechoExecucao t2 = trechoExecucao(500L, escala, trecho(100L, "T-02"), 2);
		TrechoExecucao t3 = trechoExecucao(501L, escala, trecho(101L, "T-03"), 3);
		TrechoExecucao t4 = trechoExecucao(502L, escala, trecho(102L, "T-04"), 4);

		configurarEscalaEParametros(empresa, escala, 25.0, 80.0);
		when(trechoExecucaoRepository.findByEscalaIdAndAtivoTrueOrderByOrdemAsc(10L))
			.thenReturn(List.of(t1, t2, t3, t4));

		// Conclui 2 (possível violação) e depois 3 (gera ocorrência)
		concluirTrecho(escala, t2);
		concluirTrecho(escala, t3);
		verify(ocorrenciaService).criarOrdemViolada(empresa, escala, equipamentoDa(escala), t3);
		verify(ocorrenciaService, never()).resolverAutomaticamenteOrdemViolada(any(), any());

		// Volta e conclui o trecho 1 -> primeira pendência passa a ser 4; solicita auto-fechamento
		concluirTrecho(escala, t1);
		verify(ocorrenciaService).resolverAutomaticamenteOrdemViolada(10L, 4);
	}

	private void concluirTrecho(Escala escala, TrechoExecucao execucao) {
		processarPonto(escala, execucao, 0.10);
		processarPonto(escala, execucao, 0.50);
		processarPonto(escala, execucao, 0.95);
	}

	private void configurarEscalaEParametros(Empresa empresa, Escala escala, double buffer, double limiar) {
		when(escalaRepository.findPublicadasDoAtivoNoDia(
			eq(empresa.getId()), eq(equipamentoDa(escala).getId()), any(), eq(StatusEscala.PUBLICADA)
		)).thenReturn(List.of(escala));
		when(parametroEmpresaService.snapBufferMetros(empresa.getId())).thenReturn(buffer);
		when(parametroEmpresaService.coberturaMinimaPercentual(empresa.getId())).thenReturn(limiar);
	}

	private void processarPonto(Escala escala, TrechoExecucao execucao, double progressoLinear) {
		SnapTrechoProjecao projecao = mock(SnapTrechoProjecao.class);
		when(projecao.getId()).thenReturn(execucao.getId());
		when(projecao.getDistanciaMetros()).thenReturn(3.0);
		when(projecao.getProgressoLinear()).thenReturn(progressoLinear);
		when(trechoExecucaoRepository.encontrarTrechoMaisProximo(eq(escala.getId()), anyDouble(), anyDouble(), anyDouble()))
			.thenReturn(Optional.of(projecao));
		when(trechoExecucaoRepository.findById(execucao.getId())).thenReturn(Optional.of(execucao));

		service.processar(escala.getEmpresa().getId(), escala.getEmpresa(), equipamentoDa(escala), posicao());
	}

	private void verifyNoSnapAttempt() {
		org.mockito.Mockito.verifyNoInteractions(trechoExecucaoRepository);
	}

	private Empresa empresa(Long id) {
		Empresa empresa = new Empresa();
		empresa.setId(id);
		empresa.setCodigo("EMP");
		empresa.setNome("Empresa Teste");
		empresa.setAtivo(true);
		return empresa;
	}

	private Escala escala(Long id, Empresa empresa, StatusEscala status) {
		Setor setor = new Setor();
		setor.setId(1L);
		setor.setNome("Setor 1");

		Equipamento equipamento = new Equipamento();
		equipamento.setId(1L);
		equipamento.setCodigo("LUT-0001");

		Colaborador colaborador = new Colaborador();
		colaborador.setId(1L);
		colaborador.setNome("João Silva");
		colaborador.setMatricula("M-001");
		colaborador.setEquipamento(equipamento);

		Usuario supervisor = new Usuario();
		supervisor.setId(1L);
		supervisor.setNome("Supervisor 1");

		Escala escala = new Escala();
		escala.setId(id);
		escala.setEmpresa(empresa);
		escala.setData(java.time.LocalDate.now());
		escala.setTurno(Turno.MANHA);
		escala.setSetor(setor);
		escala.getColaboradores().add(colaborador);
		escala.setSupervisor(supervisor);
		escala.setStatus(status);
		escala.setAtivo(true);
		return escala;
	}

	private Equipamento equipamentoDa(Escala escala) {
		return escala.equipamentosDosColaboradores().iterator().next();
	}

	private Trecho trecho(Long id, String codigo) {
		Setor setor = new Setor();
		setor.setId(1L);
		setor.setNome("Setor Teste");

		Trecho trecho = new Trecho();
		trecho.setId(id);
		trecho.setSetor(setor);
		trecho.setNomeRua("Rua Teste");
		trecho.setCodigo(codigo);
		trecho.setAtivo(true);
		return trecho;
	}

	private TrechoExecucao trechoExecucao(Long id, Escala escala, Trecho trecho, int ordem) {
		TrechoExecucao execucao = new TrechoExecucao();
		execucao.setId(id);
		execucao.setEmpresa(escala.getEmpresa());
		execucao.setEscala(escala);
		execucao.setTrecho(trecho);
		execucao.setOrdem(ordem);
		execucao.setStatus(StatusTrecho.PLANEJADO);
		execucao.setAtivo(true);
		return execucao;
	}

	private PosicaoGps posicao() {
		PosicaoGps posicao = new PosicaoGps();
		posicao.setGeom(GeometriaWkt.pontoDe(-23.55, -46.63));
		posicao.setCapturadoEm(Instant.now());
		return posicao;
	}
}
