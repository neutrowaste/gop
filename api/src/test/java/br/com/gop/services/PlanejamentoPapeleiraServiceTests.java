package br.com.gop.services;

import br.com.gop.models.ChecklistModelo;
import br.com.gop.models.ChecklistVersao;
import br.com.gop.models.Empresa;
import br.com.gop.models.Escala;
import br.com.gop.models.Modulo;
import br.com.gop.models.Papeleira;
import br.com.gop.models.PapeleiraDemanda;
import br.com.gop.models.PapeleiraDemandaReprogramarRequest;
import br.com.gop.models.PapeleiraDemandaResponse;
import br.com.gop.models.PlanejamentoPapeleira;
import br.com.gop.models.PlanejamentoPapeleiraRequest;
import br.com.gop.models.PlanejamentoPapeleiraResponse;
import br.com.gop.models.PlanejamentoPapeleiraServico;
import br.com.gop.models.PlanejamentoServicoItemRequest;
import br.com.gop.models.Setor;
import br.com.gop.models.StatusDemandaPapeleira;
import br.com.gop.models.StatusPlanejamentoPapeleira;
import br.com.gop.models.StatusVersaoChecklist;
import br.com.gop.models.TipoServicoPapeleira;
import br.com.gop.models.Turno;
import br.com.gop.models.Usuario;
import br.com.gop.repositories.ChecklistVersaoRepository;
import br.com.gop.repositories.EscalaRepository;
import br.com.gop.repositories.PapeleiraDemandaRepository;
import br.com.gop.repositories.PapeleiraPlanoServicoRepository;
import br.com.gop.repositories.PapeleiraRepository;
import br.com.gop.repositories.PlanejamentoPapeleiraRepository;
import br.com.gop.repositories.PlanejamentoPapeleiraServicoRepository;
import br.com.gop.repositories.UsuarioRepository;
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
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlanejamentoPapeleiraServiceTests {

	private static final Long EMPRESA_ID = 1L;
	private static final Long SETOR_ID = 10L;
	private static final Long SUPERVISOR_ID = 8L;
	private static final LocalDate DATA_PREVISTA = LocalDate.of(2026, 12, 15);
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
	private UsuarioRepository usuarioRepository;
	@Mock
	private EscalaRepository escalaRepository;
	@Mock
	private PapeleiraRepository papeleiraRepository;
	@Mock
	private PapeleiraPlanoServicoRepository planoRepository;
	@Mock
	private ChecklistVersaoRepository checklistVersaoRepository;
	@Mock
	private PlanejamentoPapeleiraRepository planejamentoRepository;
	@Mock
	private PlanejamentoPapeleiraServicoRepository planejamentoServicoRepository;
	@Mock
	private PapeleiraDemandaRepository demandaRepository;
	@Mock
	private AuditoriaService auditoriaService;

	private PlanejamentoPapeleiraService service;
	private Empresa empresa;
	private Setor setor;
	private Usuario supervisor;
	private ChecklistVersao versaoHigPublicada;
	private ChecklistVersao versaoVistPublicada;

	@BeforeEach
	void setup() {
		service = new PlanejamentoPapeleiraService(
			empresaService,
			setorService,
			papeleiraService,
			parametroEmpresaService,
			usuarioRepository,
			escalaRepository,
			papeleiraRepository,
			planoRepository,
			checklistVersaoRepository,
			planejamentoRepository,
			planejamentoServicoRepository,
			demandaRepository,
			auditoriaService,
			CLOCK_FIXO
		);

		empresa = new Empresa();
		empresa.setId(EMPRESA_ID);
		empresa.setNome("Vital");
		empresa.setAtivo(true);

		Modulo mod = new Modulo();
		mod.setId(3L);
		mod.setCodigo(PapeleiraService.CODIGO_MODULO);
		mod.setAtivo(true);

		setor = new Setor();
		setor.setId(SETOR_ID);
		setor.setCodigo("A007");
		setor.setNome("Setor A007");
		setor.setModulo(mod);
		setor.setAtivo(true);

		supervisor = new Usuario();
		supervisor.setId(SUPERVISOR_ID);
		supervisor.setNome("Supervisor Campo");
		supervisor.setAtivo(true);

		ChecklistModelo modeloHig = new ChecklistModelo();
		modeloHig.setId(50L);
		modeloHig.setCodigo("CHK-HIG-01");
		modeloHig.setNome("Checklist Higienização");
		modeloHig.setTipoServico(TipoServicoPapeleira.HIGIENIZACAO);

		versaoHigPublicada = new ChecklistVersao();
		versaoHigPublicada.setId(500L);
		versaoHigPublicada.setModelo(modeloHig);
		versaoHigPublicada.setNumeroVersao(1);
		versaoHigPublicada.setStatus(StatusVersaoChecklist.PUBLICADA);

		ChecklistModelo modeloVist = new ChecklistModelo();
		modeloVist.setId(51L);
		modeloVist.setCodigo("CHK-VIST-01");
		modeloVist.setNome("Checklist Vistoria");
		modeloVist.setTipoServico(TipoServicoPapeleira.VISTORIA);

		versaoVistPublicada = new ChecklistVersao();
		versaoVistPublicada.setId(510L);
		versaoVistPublicada.setModelo(modeloVist);
		versaoVistPublicada.setNumeroVersao(1);
		versaoVistPublicada.setStatus(StatusVersaoChecklist.PUBLICADA);

		lenient().when(empresaService.buscarEntidade(EMPRESA_ID)).thenReturn(empresa);
		lenient().when(setorService.buscarEntidade(EMPRESA_ID, SETOR_ID)).thenReturn(setor);
		lenient().when(usuarioRepository.findByIdAndEmpresaId(SUPERVISOR_ID, EMPRESA_ID)).thenReturn(Optional.of(supervisor));
		lenient().when(parametroEmpresaService.papeleiraDiasAvisoVencimento(EMPRESA_ID)).thenReturn(3);
		lenient().when(checklistVersaoRepository.findByIdAndEmpresaIdComItens(500L, EMPRESA_ID))
			.thenReturn(Optional.of(versaoHigPublicada));
		lenient().when(checklistVersaoRepository.findByIdAndEmpresaIdComItens(510L, EMPRESA_ID))
			.thenReturn(Optional.of(versaoVistPublicada));
		lenient().when(planoRepository.findByEmpresaIdAndPapeleiraIdAndTipoServico(anyLong(), anyLong(), any()))
			.thenReturn(Optional.empty());
		lenient().when(demandaRepository.existsByEmpresaIdAndPapeleiraIdAndTipoServicoAndDataPrevistaAndStatusIn(
			anyLong(), anyLong(), any(), any(), anyCollection()
		)).thenReturn(false);
		lenient().when(demandaRepository.findByEmpresaIdAndChaveDeduplicacao(anyLong(), any()))
			.thenReturn(Optional.empty());
		lenient().when(planejamentoServicoRepository.findByEmpresaIdAndPlanejamentoIdOrderByIdAsc(anyLong(), anyLong()))
			.thenReturn(List.of());

		AtomicLong seq = new AtomicLong(1000);
		lenient().when(escalaRepository.save(any(Escala.class))).thenAnswer(inv -> {
			Escala e = inv.getArgument(0);
			if (e.getId() == null) {
				e.setId(seq.getAndIncrement());
			}
			return e;
		});
		lenient().when(planejamentoRepository.save(any(PlanejamentoPapeleira.class))).thenAnswer(inv -> {
			PlanejamentoPapeleira p = inv.getArgument(0);
			if (p.getId() == null) {
				p.setId(seq.getAndIncrement());
			}
			return p;
		});
		lenient().when(planejamentoServicoRepository.save(any(PlanejamentoPapeleiraServico.class))).thenAnswer(inv -> {
			PlanejamentoPapeleiraServico s = inv.getArgument(0);
			if (s.getId() == null) {
				s.setId(seq.getAndIncrement());
			}
			return s;
		});
		lenient().when(demandaRepository.save(any(PapeleiraDemanda.class))).thenAnswer(inv -> {
			PapeleiraDemanda d = inv.getArgument(0);
			if (d.getId() == null) {
				d.setId(seq.getAndIncrement());
			}
			return d;
		});
	}

	@Test
	void criaPlanejamentoComMultiplosServicosEChecklistsGerandoUmaDemandaPorServicoEPapeleira() {
		Papeleira p1 = papeleira(700L, "PAP-0700");
		Papeleira p2 = papeleira(701L, "PAP-0701");
		when(papeleiraRepository.findByEmpresaIdAndSetorIdAndAtivoTrueOrderByCodigoAsc(EMPRESA_ID, SETOR_ID))
			.thenReturn(List.of(p1, p2));

		PlanejamentoPapeleiraResponse criado = service.criarPlanejamento(
			EMPRESA_ID,
			new PlanejamentoPapeleiraRequest(
				"Ciclo A007 Higienização + Vistoria",
				SETOR_ID,
				null,
				true,
				null,
				null,
				List.of(
					new PlanejamentoServicoItemRequest(TipoServicoPapeleira.HIGIENIZACAO, 500L),
					new PlanejamentoServicoItemRequest(TipoServicoPapeleira.VISTORIA, 510L)
				),
				SUPERVISOR_ID,
				DATA_PREVISTA,
				Turno.MANHA,
				"LOTE-01",
				null,
				true,
				false,
				null,
				true
			),
			99L
		);

		assertThat(criado.status()).isEqualTo(StatusPlanejamentoPapeleira.PUBLICADO);
		assertThat(criado.servicos()).hasSize(2);
		assertThat(criado.servicos()).extracting(s -> s.tipoServico())
			.containsExactly(TipoServicoPapeleira.HIGIENIZACAO, TipoServicoPapeleira.VISTORIA);
		// 2 papeleiras x 2 serviços = 4 demandas individuais com checklists próprios
		assertThat(criado.totalDemandas()).isEqualTo(4);
		assertThat(criado.demandasProgramadas()).isEqualTo(4);
		assertThat(criado.demandas()).filteredOn(d -> d.tipoServico() == TipoServicoPapeleira.HIGIENIZACAO)
			.hasSize(2)
			.allSatisfy(d -> assertThat(d.checklistVersaoId()).isEqualTo(500L));
		assertThat(criado.demandas()).filteredOn(d -> d.tipoServico() == TipoServicoPapeleira.VISTORIA)
			.hasSize(2)
			.allSatisfy(d -> assertThat(d.checklistVersaoId()).isEqualTo(510L));
	}

	@Test
	void bloqueiaChecklistDeServicoIncompativelNoPlanejamento() {
		assertThatThrownBy(() -> service.criarPlanejamento(
			EMPRESA_ID,
			new PlanejamentoPapeleiraRequest(
				"Teste incompatível",
				SETOR_ID,
				null,
				false,
				null,
				null,
				List.of(new PlanejamentoServicoItemRequest(TipoServicoPapeleira.VISTORIA, 500L)),
				SUPERVISOR_ID,
				DATA_PREVISTA,
				Turno.MANHA,
				null,
				null,
				true,
				false,
				null,
				false
			),
			99L
		))
			.isInstanceOf(RegraNegocioException.class)
			.hasMessageContaining("pertence ao serviço HIGIENIZACAO");
	}

	@Test
	void criaEPublicaPlanejamentoSemLutocarEIdempotenteNaRepublicacao() {
		Papeleira p1 = papeleira(700L, "PAP-0700");
		Papeleira p2 = papeleira(701L, "PAP-0701");
		when(papeleiraRepository.findByEmpresaIdAndSetorIdAndAtivoTrueOrderByCodigoAsc(EMPRESA_ID, SETOR_ID))
			.thenReturn(List.of(p1, p2));

		PlanejamentoPapeleiraResponse criado = service.criarPlanejamento(
			EMPRESA_ID,
			new PlanejamentoPapeleiraRequest(
				"Ciclo A007 Dezembro",
				SETOR_ID,
				null,
				true,
				TipoServicoPapeleira.HIGIENIZACAO,
				500L,
				null,
				SUPERVISOR_ID,
				DATA_PREVISTA,
				Turno.MANHA,
				"LOTE-01",
				null,
				true,
				false,
				null,
				false
			),
			99L
		);

		assertThat(criado.status()).isEqualTo(StatusPlanejamentoPapeleira.RASCUNHO);
		assertThat(criado.escalaId()).isNotNull();
		assertThat(criado.totalDemandas()).isEqualTo(2);
		assertThat(criado.demandasPendentes()).isEqualTo(2);

		PlanejamentoPapeleira entidade = new PlanejamentoPapeleira();
		entidade.setId(criado.id());
		entidade.setEmpresa(empresa);
		entidade.setTitulo(criado.titulo());
		entidade.setSetor(setor);
		entidade.setChecklistVersao(versaoHigPublicada);
		entidade.setSupervisor(supervisor);
		entidade.setTipoServico(TipoServicoPapeleira.HIGIENIZACAO);
		entidade.setDataPrevista(DATA_PREVISTA);
		entidade.setTurno(Turno.MANHA);
		entidade.setStatus(StatusPlanejamentoPapeleira.RASCUNHO);

		PapeleiraDemanda d1 = demanda(1L, entidade, p1, StatusDemandaPapeleira.PENDENTE);
		PapeleiraDemanda d2 = demanda(2L, entidade, p2, StatusDemandaPapeleira.PENDENTE);

		when(planejamentoRepository.findByIdAndEmpresaId(criado.id(), EMPRESA_ID)).thenReturn(Optional.of(entidade));
		when(demandaRepository.findByEmpresaIdAndPlanejamentoIdOrderByPapeleiraCodigoAsc(EMPRESA_ID, criado.id()))
			.thenReturn(List.of(d1, d2));

		PlanejamentoPapeleiraResponse pub1 = service.publicarPlanejamento(EMPRESA_ID, criado.id(), 99L);
		PlanejamentoPapeleiraResponse pub2 = service.publicarPlanejamento(EMPRESA_ID, criado.id(), 99L);

		assertThat(pub1.status()).isEqualTo(StatusPlanejamentoPapeleira.PUBLICADO);
		assertThat(pub1.demandasProgramadas()).isEqualTo(2);
		assertThat(pub2.status()).isEqualTo(StatusPlanejamentoPapeleira.PUBLICADO);
		assertThat(pub2.demandasProgramadas()).isEqualTo(2);
		verify(auditoriaService, times(1))
			.registrar(eq(empresa), eq("PLANEJAMENTO_PAPELEIRA_PUBLICADO"), eq("PlanejamentoPapeleira"), eq(criado.id()), any());
	}

	@Test
	void bloqueiaPlanejamentoComChecklistEmRascunho() {
		ChecklistVersao rascunho = new ChecklistVersao();
		rascunho.setId(501L);
		rascunho.setStatus(StatusVersaoChecklist.RASCUNHO);
		when(checklistVersaoRepository.findByIdAndEmpresaIdComItens(501L, EMPRESA_ID)).thenReturn(Optional.of(rascunho));

		assertThatThrownBy(() -> service.criarPlanejamento(
			EMPRESA_ID,
			new PlanejamentoPapeleiraRequest(
				"Teste",
				SETOR_ID,
				null,
				false,
				TipoServicoPapeleira.HIGIENIZACAO,
				501L,
				null,
				SUPERVISOR_ID,
				DATA_PREVISTA,
				Turno.MANHA,
				null,
				null,
				true,
				false,
				null,
				false
			),
			99L
		))
			.isInstanceOf(RegraNegocioException.class)
			.hasMessageContaining("PUBLICADA");
	}

	@Test
	void reprogramaDemandaComAuditoriaEBloqueiaSeConcluida() {
		PlanejamentoPapeleira plan = new PlanejamentoPapeleira();
		plan.setId(300L);
		plan.setTitulo("Ciclo A007");
		Papeleira p1 = papeleira(700L, "PAP-0700");
		PapeleiraDemanda aberta = demanda(10L, plan, p1, StatusDemandaPapeleira.PROGRAMADA);
		PapeleiraDemanda concluida = demanda(11L, plan, p1, StatusDemandaPapeleira.CONCLUIDA);

		when(demandaRepository.findByIdAndEmpresaId(10L, EMPRESA_ID)).thenReturn(Optional.of(aberta));
		when(demandaRepository.findByIdAndEmpresaId(11L, EMPRESA_ID)).thenReturn(Optional.of(concluida));

		PapeleiraDemandaResponse reprogramada = service.reprogramarDemanda(
			EMPRESA_ID,
			10L,
			new PapeleiraDemandaReprogramarRequest(
				DATA_PREVISTA.plusDays(1),
				Turno.TARDE,
				SUPERVISOR_ID,
				"Chuva intensa na região"
			),
			99L
		);

		assertThat(reprogramada.dataPrevista()).isEqualTo(DATA_PREVISTA.plusDays(1));
		assertThat(reprogramada.turno()).isEqualTo(Turno.TARDE);
		assertThat(reprogramada.motivoReprogramacao()).isEqualTo("Chuva intensa na região");
		verify(auditoriaService)
			.registrar(eq(empresa), eq("DEMANDA_PAPELEIRA_REPROGRAMADA"), eq("PapeleiraDemanda"), eq(10L), any());

		assertThatThrownBy(() -> service.reprogramarDemanda(
			EMPRESA_ID,
			11L,
			new PapeleiraDemandaReprogramarRequest(DATA_PREVISTA.plusDays(2), Turno.MANHA, SUPERVISOR_ID, "Tentativa"),
			99L
		))
			.isInstanceOf(RegraNegocioException.class)
			.hasMessageContaining("CONCLUIDA");
	}

	@Test
	void cancelarPlanejamentoPreservaDemandasJaConcluidas() {
		PlanejamentoPapeleira plan = new PlanejamentoPapeleira();
		plan.setId(400L);
		plan.setEmpresa(empresa);
		plan.setTitulo("Ciclo A007");
		plan.setSetor(setor);
		plan.setChecklistVersao(versaoHigPublicada);
		plan.setSupervisor(supervisor);
		plan.setTipoServico(TipoServicoPapeleira.HIGIENIZACAO);
		plan.setDataPrevista(DATA_PREVISTA);
		plan.setTurno(Turno.MANHA);
		plan.setStatus(StatusPlanejamentoPapeleira.PUBLICADO);

		PapeleiraDemanda concluida = demanda(20L, plan, papeleira(700L, "PAP-0700"), StatusDemandaPapeleira.CONCLUIDA);
		PapeleiraDemanda programada = demanda(21L, plan, papeleira(701L, "PAP-0701"), StatusDemandaPapeleira.PROGRAMADA);

		when(planejamentoRepository.findByIdAndEmpresaId(400L, EMPRESA_ID)).thenReturn(Optional.of(plan));
		when(demandaRepository.findByEmpresaIdAndPlanejamentoIdOrderByPapeleiraCodigoAsc(EMPRESA_ID, 400L))
			.thenReturn(List.of(concluida, programada));

		PlanejamentoPapeleiraResponse res = service.cancelarPlanejamento(EMPRESA_ID, 400L, "Reprogramação contratual", 99L);

		assertThat(res.status()).isEqualTo(StatusPlanejamentoPapeleira.CANCELADO);
		assertThat(concluida.getStatus()).isEqualTo(StatusDemandaPapeleira.CONCLUIDA);
		assertThat(programada.getStatus()).isEqualTo(StatusDemandaPapeleira.CANCELADA);
	}

	private Papeleira papeleira(Long id, String codigo) {
		Papeleira p = new Papeleira();
		p.setId(id);
		p.setEmpresa(empresa);
		p.setSetor(setor);
		p.setCodigo(codigo);
		p.setGeom(GeometriaWkt.pontoDe(-8.047, -34.881));
		p.setAtivo(true);
		return p;
	}

	private PapeleiraDemanda demanda(Long id, PlanejamentoPapeleira plan, Papeleira p, StatusDemandaPapeleira status) {
		PapeleiraDemanda d = new PapeleiraDemanda();
		d.setId(id);
		d.setEmpresa(empresa);
		d.setPlanejamento(plan);
		d.setPapeleira(p);
		d.setChecklistVersao(versaoHigPublicada);
		d.setSupervisor(supervisor);
		d.setTipoServico(TipoServicoPapeleira.HIGIENIZACAO);
		d.setDataPrevista(DATA_PREVISTA);
		d.setDataVencimento(DATA_PREVISTA);
		d.setTurno(Turno.MANHA);
		d.setStatus(status);
		d.setChaveDeduplicacao("plan:" + plan.getId() + ":pap:" + p.getId() + ":srv:HIGIENIZACAO");
		return d;
	}
}
