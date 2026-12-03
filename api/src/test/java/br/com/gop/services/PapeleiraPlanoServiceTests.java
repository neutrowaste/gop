package br.com.gop.services;

import br.com.gop.models.Empresa;
import br.com.gop.models.Modulo;
import br.com.gop.models.Papeleira;
import br.com.gop.models.PapeleiraAlertaResponse;
import br.com.gop.models.PapeleiraPlanoLoteResponse;
import br.com.gop.models.PapeleiraPlanoLoteSetorRequest;
import br.com.gop.models.PapeleiraPlanoServico;
import br.com.gop.models.RegraCicloPapeleira;
import br.com.gop.models.Setor;
import br.com.gop.models.SituacaoPrazoPapeleira;
import br.com.gop.models.TipoServicoPapeleira;
import br.com.gop.repositories.PapeleiraPlanoServicoRepository;
import br.com.gop.repositories.PapeleiraRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PapeleiraPlanoServiceTests {

	private static final Long EMPRESA_ID = 1L;
	private static final Long SETOR_ID = 10L;
	private static final Clock CLOCK_FIXO = Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC);

	@Mock
	private EmpresaService empresaService;
	@Mock
	private SetorService setorService;
	@Mock
	private PapeleiraService papeleiraService;
	@Mock
	private ParametroEmpresaService parametroEmpresaService;
	@Mock
	private PapeleiraRepository papeleiraRepository;
	@Mock
	private PapeleiraPlanoServicoRepository planoRepository;
	@Mock
	private AuditoriaService auditoriaService;

	private PapeleiraPlanoService service;

	@BeforeEach
	void setup() {
		service = new PapeleiraPlanoService(
			empresaService,
			setorService,
			papeleiraService,
			parametroEmpresaService,
			papeleiraRepository,
			planoRepository,
			auditoriaService,
			CLOCK_FIXO
		);
	}

	@Test
	void calculaProximoVencimentoPorIntervaloAposExecucaoValidaECicloFixo() {
		LocalDate inicio = LocalDate.of(2026, 12, 1);
		LocalDate execucao = LocalDate.of(2026, 12, 5);

		// Sem execução prévia: vence no início da vigência
		assertThat(PapeleiraPlanoService.calcularProximoVencimento(
			RegraCicloPapeleira.INTERVALO_EXECUCAO, 15, inicio, null
		)).isEqualTo(inicio);

		// Intervalo relativo: 05/12 + 15 dias = 20/12
		assertThat(PapeleiraPlanoService.calcularProximoVencimento(
			RegraCicloPapeleira.INTERVALO_EXECUCAO, 15, inicio, execucao
		)).isEqualTo(LocalDate.of(2026, 12, 20));

		// Ciclo fixo (início 01/12, ciclos de 15d -> 01/12, 16/12, 31/12): execução em 05/12 fecha ciclo 1 -> próximo 16/12
		assertThat(PapeleiraPlanoService.calcularProximoVencimento(
			RegraCicloPapeleira.CICLO_FIXO, 15, inicio, execucao
		)).isEqualTo(LocalDate.of(2026, 12, 16));
	}

	@Test
	void avaliaSituacaoPrazoNoPrazoAVencerEVencida() {
		LocalDate hoje = LocalDate.of(2026, 12, 10);
		assertThat(PapeleiraPlanoService.avaliarSituacaoPrazo(LocalDate.of(2026, 12, 15), 3, hoje))
			.isEqualTo(SituacaoPrazoPapeleira.NO_PRAZO);
		assertThat(PapeleiraPlanoService.avaliarSituacaoPrazo(LocalDate.of(2026, 12, 12), 3, hoje))
			.isEqualTo(SituacaoPrazoPapeleira.A_VENCER);
		assertThat(PapeleiraPlanoService.avaliarSituacaoPrazo(LocalDate.of(2026, 12, 9), 3, hoje))
			.isEqualTo(SituacaoPrazoPapeleira.VENCIDA);
	}

	@Test
	void aplicaPlanoEmLotePorSetorSemSobrescreverExistentesPorPadrao() {
		Empresa empresa = empresa();
		Setor setor = setorPapeleiras();
		Papeleira p1 = papeleira(100L, empresa, setor, "PAP-0700");
		Papeleira p2 = papeleira(101L, empresa, setor, "PAP-0701");
		PapeleiraPlanoServico planoExistente = new PapeleiraPlanoServico();
		planoExistente.setId(500L);
		planoExistente.setEmpresa(empresa);
		planoExistente.setPapeleira(p1);
		planoExistente.setTipoServico(TipoServicoPapeleira.HIGIENIZACAO);

		when(empresaService.buscarEntidade(EMPRESA_ID)).thenReturn(empresa);
		when(setorService.buscarEntidade(EMPRESA_ID, SETOR_ID)).thenReturn(setor);
		when(parametroEmpresaService.papeleiraDiasAvisoVencimento(EMPRESA_ID)).thenReturn(3);
		when(papeleiraRepository.findByEmpresaIdAndSetorIdAndAtivoTrueOrderByCodigoAsc(EMPRESA_ID, SETOR_ID))
			.thenReturn(List.of(p1, p2));
		when(planoRepository.findByEmpresaIdAndPapeleiraIdAndTipoServico(EMPRESA_ID, 100L, TipoServicoPapeleira.HIGIENIZACAO))
			.thenReturn(Optional.of(planoExistente));
		when(planoRepository.findByEmpresaIdAndPapeleiraIdAndTipoServico(EMPRESA_ID, 101L, TipoServicoPapeleira.HIGIENIZACAO))
			.thenReturn(Optional.empty());
		when(planoRepository.save(any(PapeleiraPlanoServico.class))).thenAnswer(inv -> inv.getArgument(0));

		PapeleiraPlanoLoteResponse res = service.aplicarEmLotePorSetor(
			EMPRESA_ID,
			new PapeleiraPlanoLoteSetorRequest(
				SETOR_ID,
				TipoServicoPapeleira.HIGIENIZACAO,
				RegraCicloPapeleira.INTERVALO_EXECUCAO,
				10,
				LocalDate.of(2026, 12, 1),
				null,
				null,
				false
			)
		);

		assertThat(res.papeleirasAtivasNoSetor()).isEqualTo(2);
		assertThat(res.planosCriados()).isEqualTo(1);
		assertThat(res.planosAtualizados()).isEqualTo(0);
		assertThat(res.planosIgnorados()).isEqualTo(1);
	}

	@Test
	void registraAvisoDeVencimentoSemDuplicarNoMesmoCiclo() {
		Empresa empresa = empresa();
		Setor setor = setorPapeleiras();
		Papeleira p1 = papeleira(100L, empresa, setor, "PAP-0700");
		PapeleiraPlanoServico plano = new PapeleiraPlanoServico();
		plano.setId(600L);
		plano.setEmpresa(empresa);
		plano.setPapeleira(p1);
		plano.setTipoServico(TipoServicoPapeleira.HIGIENIZACAO);
		plano.setProximoVencimento(LocalDate.of(2026, 12, 11));
		plano.setDiasAvisoPrevio(3);

		when(empresaService.buscarEntidade(EMPRESA_ID)).thenReturn(empresa);
		when(planoRepository.findByIdAndEmpresaId(600L, EMPRESA_ID)).thenReturn(Optional.of(plano));
		when(parametroEmpresaService.papeleiraDestinatariosAlerta(EMPRESA_ID)).thenReturn("ops@vital.com");
		when(planoRepository.save(any(PapeleiraPlanoServico.class))).thenAnswer(inv -> inv.getArgument(0));

		PapeleiraAlertaResponse primeiro = service.registrarEnvioAviso(EMPRESA_ID, 600L);
		PapeleiraAlertaResponse segundo = service.registrarEnvioAviso(EMPRESA_ID, 600L);

		assertThat(primeiro.avisoJaRegistradoNesteCiclo()).isTrue();
		assertThat(segundo.avisoJaRegistradoNesteCiclo()).isTrue();
		verify(auditoriaService, times(1))
			.registrar(eq(empresa), eq("PAPELEIRA_ALERTA_REGISTRADO"), eq("PapeleiraPlanoServico"), eq(600L), any());
	}

	private static Empresa empresa() {
		Empresa e = new Empresa();
		e.setId(EMPRESA_ID);
		e.setNome("Vital");
		e.setAtivo(true);
		return e;
	}

	private static Setor setorPapeleiras() {
		Modulo m = new Modulo();
		m.setId(3L);
		m.setCodigo(PapeleiraService.CODIGO_MODULO);
		m.setAtivo(true);
		Setor s = new Setor();
		s.setId(SETOR_ID);
		s.setCodigo("A007");
		s.setNome("Setor A007");
		s.setModulo(m);
		s.setAtivo(true);
		return s;
	}

	private static Papeleira papeleira(Long id, Empresa e, Setor s, String codigo) {
		Papeleira p = new Papeleira();
		p.setId(id);
		p.setEmpresa(e);
		p.setSetor(s);
		p.setCodigo(codigo);
		p.setGeom(GeometriaWkt.pontoDe(-8.047, -34.881));
		p.setAtivo(true);
		return p;
	}
}
