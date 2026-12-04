package br.com.gop.services;

import br.com.gop.models.ChecklistVersao;
import br.com.gop.models.Empresa;
import br.com.gop.models.Escala;
import br.com.gop.models.EscalaPapeleiraServico;
import br.com.gop.models.ModoSelecaoPapeleira;
import br.com.gop.models.Papeleira;
import br.com.gop.models.PapeleiraDemanda;
import br.com.gop.models.PapeleiraDemandaReprogramarRequest;
import br.com.gop.models.PapeleiraDemandaResponse;
import br.com.gop.models.PapeleiraPlanoServico;
import br.com.gop.models.PlanejamentoPapeleira;
import br.com.gop.models.PlanejamentoPapeleiraRequest;
import br.com.gop.models.PlanejamentoPapeleiraResponse;
import br.com.gop.models.PlanejamentoPapeleiraServico;
import br.com.gop.models.PlanejamentoServicoItemRequest;
import br.com.gop.models.PlanejamentoServicoItemResponse;
import br.com.gop.models.Setor;
import br.com.gop.models.SituacaoPrazoPapeleira;
import br.com.gop.models.StatusDemandaPapeleira;
import br.com.gop.models.StatusEscala;
import br.com.gop.models.StatusPlanejamentoPapeleira;
import br.com.gop.models.StatusVersaoChecklist;
import br.com.gop.models.TipoEscala;
import br.com.gop.models.TipoServicoPapeleira;
import br.com.gop.models.Usuario;
import br.com.gop.repositories.ChecklistVersaoRepository;
import br.com.gop.repositories.EscalaRepository;
import br.com.gop.repositories.PapeleiraDemandaRepository;
import br.com.gop.repositories.PapeleiraPlanoServicoRepository;
import br.com.gop.repositories.PapeleiraRepository;
import br.com.gop.repositories.PlanejamentoPapeleiraRepository;
import br.com.gop.repositories.PlanejamentoPapeleiraServicoRepository;
import br.com.gop.repositories.UsuarioRepository;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Planejamento e publicação de demandas de Papeleiras (PAP-001 Etapa 3 — WEB-11 a WEB-15).
 * Suporta múltiplos serviços/checklists por planejamento (ex.: Higienização + Vistoria na mesma visita),
 * opera com supervisores via celular/GPS (sem Lutocar) e garante publicação estritamente idempotente.
 */
@Service
@Profile("postgres")
public class PlanejamentoPapeleiraService {

	private static final Logger LOGGER = LoggerFactory.getLogger(PlanejamentoPapeleiraService.class);

	private static final Set<StatusDemandaPapeleira> STATUS_ATIVOS_NO_DIA = EnumSet.of(
		StatusDemandaPapeleira.PROGRAMADA,
		StatusDemandaPapeleira.EM_EXECUCAO
	);

	private record ServicoChecklistResolvido(TipoServicoPapeleira tipoServico, ChecklistVersao checklistVersao) {
	}

	private final EmpresaService empresaService;
	private final SetorService setorService;
	private final PapeleiraService papeleiraService;
	private final ParametroEmpresaService parametroEmpresaService;
	private final UsuarioRepository usuarioRepository;
	private final EscalaRepository escalaRepository;
	private final PapeleiraRepository papeleiraRepository;
	private final PapeleiraPlanoServicoRepository planoRepository;
	private final ChecklistVersaoRepository checklistVersaoRepository;
	private final PlanejamentoPapeleiraRepository planejamentoRepository;
	private final PlanejamentoPapeleiraServicoRepository planejamentoServicoRepository;
	private final PapeleiraDemandaRepository demandaRepository;
	private final AuditoriaService auditoriaService;
	private final Clock clock;

	@Autowired
	public PlanejamentoPapeleiraService(
		EmpresaService empresaService,
		SetorService setorService,
		PapeleiraService papeleiraService,
		ParametroEmpresaService parametroEmpresaService,
		UsuarioRepository usuarioRepository,
		EscalaRepository escalaRepository,
		PapeleiraRepository papeleiraRepository,
		PapeleiraPlanoServicoRepository planoRepository,
		ChecklistVersaoRepository checklistVersaoRepository,
		PlanejamentoPapeleiraRepository planejamentoRepository,
		PlanejamentoPapeleiraServicoRepository planejamentoServicoRepository,
		PapeleiraDemandaRepository demandaRepository,
		AuditoriaService auditoriaService
	) {
		this(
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
			Clock.system(EscalaService.FUSO_OPERACIONAL)
		);
	}

	PlanejamentoPapeleiraService(
		EmpresaService empresaService,
		SetorService setorService,
		PapeleiraService papeleiraService,
		ParametroEmpresaService parametroEmpresaService,
		UsuarioRepository usuarioRepository,
		EscalaRepository escalaRepository,
		PapeleiraRepository papeleiraRepository,
		PapeleiraPlanoServicoRepository planoRepository,
		ChecklistVersaoRepository checklistVersaoRepository,
		PlanejamentoPapeleiraRepository planejamentoRepository,
		PlanejamentoPapeleiraServicoRepository planejamentoServicoRepository,
		PapeleiraDemandaRepository demandaRepository,
		AuditoriaService auditoriaService,
		Clock clock
	) {
		this.empresaService = empresaService;
		this.setorService = setorService;
		this.papeleiraService = papeleiraService;
		this.parametroEmpresaService = parametroEmpresaService;
		this.usuarioRepository = usuarioRepository;
		this.escalaRepository = escalaRepository;
		this.papeleiraRepository = papeleiraRepository;
		this.planoRepository = planoRepository;
		this.checklistVersaoRepository = checklistVersaoRepository;
		this.planejamentoRepository = planejamentoRepository;
		this.planejamentoServicoRepository = planejamentoServicoRepository;
		this.demandaRepository = demandaRepository;
		this.auditoriaService = auditoriaService;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<PlanejamentoPapeleiraResponse> listarPlanejamentos(
		Long empresaId,
		Long setorId,
		StatusPlanejamentoPapeleira status,
		TipoServicoPapeleira tipoServico,
		LocalDate dataInicio,
		LocalDate dataFim
	) {
		empresaService.buscarEntidade(empresaId);
		papeleiraService.garantirModuloHabilitado(empresaId);

		Specification<PlanejamentoPapeleira> spec = (root, query, cb) -> {
			List<Predicate> p = new ArrayList<>();
			p.add(cb.equal(root.get("empresa").get("id"), empresaId));
			if (setorId != null) {
				p.add(cb.equal(root.get("setor").get("id"), setorId));
			}
			if (status != null) {
				p.add(cb.equal(root.get("status"), status));
			}
			if (tipoServico != null) {
				p.add(cb.equal(root.get("tipoServico"), tipoServico));
			}
			if (dataInicio != null) {
				p.add(cb.greaterThanOrEqualTo(root.get("dataPrevista"), dataInicio));
			}
			if (dataFim != null) {
				p.add(cb.lessThanOrEqualTo(root.get("dataPrevista"), dataFim));
			}
			return cb.and(p.toArray(new Predicate[0]));
		};

		Sort sort = Sort.by(Sort.Order.desc("dataPrevista"), Sort.Order.desc("id"));
		int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
		LocalDate hoje = hoje();
		return planejamentoRepository.findAll(spec, sort).stream()
			.map(plan -> {
				List<PlanejamentoPapeleiraServico> servicos = carregarServicosDoPlanejamento(empresaId, plan);
				List<PapeleiraDemanda> demandas = demandaRepository
					.findByEmpresaIdAndPlanejamentoIdOrderByPapeleiraCodigoAsc(empresaId, plan.getId());
				return paraPlanejamentoResponse(plan, servicos, demandas, 0, false, diasAvisoPadrao, hoje);
			})
			.toList();
	}

	@Transactional(readOnly = true)
	public PlanejamentoPapeleiraResponse buscarPlanejamento(Long empresaId, Long id) {
		empresaService.buscarEntidade(empresaId);
		papeleiraService.garantirModuloHabilitado(empresaId);
		PlanejamentoPapeleira plan = buscarPlanejamentoEntidade(empresaId, id);
		List<PlanejamentoPapeleiraServico> servicos = carregarServicosDoPlanejamento(empresaId, plan);
		List<PapeleiraDemanda> demandas = demandaRepository
			.findByEmpresaIdAndPlanejamentoIdOrderByPapeleiraCodigoAsc(empresaId, plan.getId());
		int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
		return paraPlanejamentoResponse(plan, servicos, demandas, 0, true, diasAvisoPadrao, hoje());
	}

	@Transactional(readOnly = true)
	public Optional<PlanejamentoPapeleiraResponse> buscarPlanejamentoPorEscala(Long empresaId, Long escalaId) {
		empresaService.buscarEntidade(empresaId);
		papeleiraService.garantirModuloHabilitado(empresaId);
		return planejamentoRepository.findFirstByEmpresaIdAndEscalaIdOrderByIdDesc(empresaId, escalaId)
			.map(plan -> {
				List<PlanejamentoPapeleiraServico> servicos = carregarServicosDoPlanejamento(empresaId, plan);
				List<PapeleiraDemanda> demandas = demandaRepository
					.findByEmpresaIdAndPlanejamentoIdOrderByPapeleiraCodigoAsc(empresaId, plan.getId());
				int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
				return paraPlanejamentoResponse(plan, servicos, demandas, 0, true, diasAvisoPadrao, hoje());
			});
	}

	/**
	 * Materializa (de forma idempotente) o planejamento e as demandas individuais de papeleiras
	 * vinculadas a uma Escala unificada (avulsa ou instância diária gerada pela frequência).
	 */
	@Transactional
	public Optional<PlanejamentoPapeleiraResponse> materializarParaEscala(
		Escala escala,
		List<EscalaPapeleiraServico> servicosEscala,
		Long usuarioId,
		boolean exigirElegiveis
	) {
		if (escala == null || !escala.isPapeleiras() || escala.getData() == null) {
			return Optional.empty();
		}
		Long empresaId = escala.getEmpresa().getId();
		Optional<PlanejamentoPapeleira> existente = planejamentoRepository
			.findFirstByEmpresaIdAndEscalaIdOrderByIdDesc(empresaId, escala.getId());
		if (existente.isPresent()) {
			PlanejamentoPapeleira plan = existente.get();
			List<PlanejamentoPapeleiraServico> servicos = carregarServicosDoPlanejamento(empresaId, plan);
			List<PapeleiraDemanda> demandas = demandaRepository
				.findByEmpresaIdAndPlanejamentoIdOrderByPapeleiraCodigoAsc(empresaId, plan.getId());
			int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
			return Optional.of(paraPlanejamentoResponse(plan, servicos, demandas, 0, true, diasAvisoPadrao, hoje()));
		}
		if (servicosEscala == null || servicosEscala.isEmpty()) {
			return Optional.empty();
		}

		papeleiraService.garantirModuloHabilitado(empresaId);
		List<ServicoChecklistResolvido> servicosResolvidos = servicosEscala.stream()
			.map(s -> new ServicoChecklistResolvido(s.getTipoServico(), s.getChecklistVersao()))
			.toList();

		List<Papeleira> selecionadas = resolverPapeleirasParaEscala(
			empresaId,
			escala.getSetor(),
			escala.getPapeleiraModoSelecao(),
			escala.getPapeleiraIdsSelecionadas(),
			servicosResolvidos,
			escala.getData()
		);
		if (selecionadas.isEmpty()) {
			if (exigirElegiveis) {
				throw new RegraNegocioException(
					"Nenhuma papeleira elegível encontrada para esta escala. Verifique o setor ou o critério de seleção."
				);
			}
			LOGGER.info(
				"Frequência de papeleiras sem pontos elegíveis na data: escalaId={}, setorId={}, data={}, modo={}",
				escala.getId(),
				escala.getSetor().getId(),
				escala.getData(),
				escala.getPapeleiraModoSelecao()
			);
			return Optional.empty();
		}

		Empresa empresa = escala.getEmpresa();
		ServicoChecklistResolvido principal = servicosResolvidos.get(0);
		PlanejamentoPapeleira plan = new PlanejamentoPapeleira();
		plan.setEmpresa(empresa);
		plan.setTitulo("Escala " + escala.getSetor().getNome() + " · " + escala.getData());
		plan.setSetor(escala.getSetor());
		plan.setEscala(escala);
		plan.setTipoServico(principal.tipoServico());
		plan.setChecklistVersao(principal.checklistVersao());
		plan.setSupervisor(escala.getSupervisor());
		plan.setDataPrevista(escala.getData());
		plan.setTurno(escala.getTurno());
		plan.setStatus(StatusPlanejamentoPapeleira.RASCUNHO);
		plan.setAtivo(true);
		planejamentoRepository.save(plan);

		List<PlanejamentoPapeleiraServico> servicosSalvos = new ArrayList<>();
		for (ServicoChecklistResolvido item : servicosResolvidos) {
			PlanejamentoPapeleiraServico vinculo = new PlanejamentoPapeleiraServico();
			vinculo.setEmpresa(empresa);
			vinculo.setPlanejamento(plan);
			vinculo.setTipoServico(item.tipoServico());
			vinculo.setChecklistVersao(item.checklistVersao());
			planejamentoServicoRepository.save(vinculo);
			servicosSalvos.add(vinculo);
		}

		List<PapeleiraDemanda> criadas = new ArrayList<>();
		int ignoradasDuplicidade = 0;
		for (Papeleira papeleira : selecionadas) {
			for (ServicoChecklistResolvido item : servicosResolvidos) {
				boolean jaAtivaNoDia = demandaRepository.existsByEmpresaIdAndPapeleiraIdAndTipoServicoAndDataPrevistaAndStatusIn(
					empresaId,
					papeleira.getId(),
					item.tipoServico(),
					escala.getData(),
					STATUS_ATIVOS_NO_DIA
				);
				if (jaAtivaNoDia) {
					ignoradasDuplicidade++;
					continue;
				}
				PapeleiraPlanoServico planoServico = planoRepository
					.findByEmpresaIdAndPapeleiraIdAndTipoServico(empresaId, papeleira.getId(), item.tipoServico())
					.filter(PapeleiraPlanoServico::isAtivo)
					.orElse(null);

				String chaveDedup = chaveDeduplicacao(plan.getId(), papeleira.getId(), item.tipoServico());
				if (demandaRepository.findByEmpresaIdAndChaveDeduplicacao(empresaId, chaveDedup).isPresent()) {
					ignoradasDuplicidade++;
					continue;
				}

				PapeleiraDemanda demanda = new PapeleiraDemanda();
				demanda.setEmpresa(empresa);
				demanda.setPlanejamento(plan);
				demanda.setEscala(escala);
				demanda.setPapeleira(papeleira);
				demanda.setPlanoServico(planoServico);
				demanda.setChecklistVersao(item.checklistVersao());
				demanda.setSupervisor(escala.getSupervisor());
				demanda.setTipoServico(item.tipoServico());
				demanda.setDataPrevista(escala.getData());
				demanda.setDataVencimento(planoServico != null ? planoServico.getProximoVencimento() : escala.getData());
				demanda.setTurno(escala.getTurno());
				demanda.setStatus(StatusDemandaPapeleira.PENDENTE);
				demanda.setChaveDeduplicacao(chaveDedup);
				demandaRepository.save(demanda);
				criadas.add(demanda);
			}
		}

		if (criadas.isEmpty()) {
			planejamentoServicoRepository.deleteAll(servicosSalvos);
			planejamentoRepository.delete(plan);
			if (exigirElegiveis) {
				throw new ConflitoNegocioException(
					"Todas as papeleiras selecionadas já possuem demanda programada/em execução para esta data e serviço(s)"
				);
			}
			return Optional.empty();
		}

		auditoriaService.registrar(
			empresa,
			"PLANEJAMENTO_PAPELEIRA_CRIADO",
			"PlanejamentoPapeleira",
			plan.getId(),
			payloadPlanejamento(plan, servicosSalvos, criadas.size(), ignoradasDuplicidade)
		);

		if (escala.getStatus() == StatusEscala.PUBLICADA) {
			PlanejamentoPapeleiraResponse publicado = publicarPlanejamentoInterno(empresa, plan, servicosSalvos, criadas, usuarioId);
			return Optional.of(comIgnoradas(publicado, ignoradasDuplicidade));
		}

		int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
		return Optional.of(paraPlanejamentoResponse(plan, servicosSalvos, criadas, ignoradasDuplicidade, true, diasAvisoPadrao, hoje()));
	}

	@Transactional
	public void publicarPorEscala(Long empresaId, Long escalaId, Long usuarioId) {
		planejamentoRepository.findFirstByEmpresaIdAndEscalaIdOrderByIdDesc(empresaId, escalaId)
			.filter(plan -> plan.getStatus() == StatusPlanejamentoPapeleira.RASCUNHO)
			.ifPresent(plan -> publicarPlanejamento(empresaId, plan.getId(), usuarioId));
	}

	@Transactional
	public void cancelarPorEscala(Long empresaId, Long escalaId, String motivo, Long usuarioId) {
		planejamentoRepository.findFirstByEmpresaIdAndEscalaIdOrderByIdDesc(empresaId, escalaId)
			.filter(plan -> plan.getStatus() != StatusPlanejamentoPapeleira.CANCELADO)
			.ifPresent(plan -> cancelarPlanejamento(empresaId, plan.getId(), motivo, usuarioId));
	}

	@Transactional
	public void atualizarSupervisorPorEscala(Long empresaId, Long escalaId, Usuario novoSupervisor) {
		planejamentoRepository.findFirstByEmpresaIdAndEscalaIdOrderByIdDesc(empresaId, escalaId)
			.filter(plan -> plan.isAtivo() && plan.getStatus() != StatusPlanejamentoPapeleira.CANCELADO)
			.ifPresent(plan -> {
				plan.setSupervisor(novoSupervisor);
				planejamentoRepository.save(plan);
				List<PapeleiraDemanda> demandas = demandaRepository
					.findByEmpresaIdAndPlanejamentoIdOrderByPapeleiraCodigoAsc(empresaId, plan.getId());
				for (PapeleiraDemanda d : demandas) {
					if (d.getStatus() == StatusDemandaPapeleira.PENDENTE
						|| d.getStatus() == StatusDemandaPapeleira.PROGRAMADA) {
						d.setSupervisor(novoSupervisor);
						demandaRepository.save(d);
					}
				}
			});
	}

	@Transactional
	public PlanejamentoPapeleiraResponse criarPlanejamento(
		Long empresaId,
		PlanejamentoPapeleiraRequest request,
		Long usuarioId
	) {
		Empresa empresa = empresaAtiva(empresaId);
		papeleiraService.garantirModuloHabilitado(empresaId);

		Setor setor = validarSetorPapeleiras(empresaId, request.setorId());
		Usuario supervisor = buscarSupervisorAtivo(empresaId, request.supervisorUsuarioId());
		List<ServicoChecklistResolvido> servicosResolvidos = resolverServicosEChecklists(empresaId, request);
		List<Papeleira> selecionadas = resolverPapeleirasDoPlanejamento(empresaId, setor, request, servicosResolvidos);

		if (selecionadas.isEmpty()) {
			throw new RegraNegocioException(
				"Nenhuma papeleira elegível encontrada para este planejamento. Verifique o setor ou os filtros escolhidos."
			);
		}

		Escala escala = resolverOuCriarEscalaSemLutocar(empresa, setor, supervisor, request);
		ServicoChecklistResolvido principal = servicosResolvidos.get(0);

		PlanejamentoPapeleira plan = new PlanejamentoPapeleira();
		plan.setEmpresa(empresa);
		plan.setTitulo(request.titulo().trim());
		plan.setSetor(setor);
		plan.setEscala(escala);
		plan.setTipoServico(principal.tipoServico());
		plan.setChecklistVersao(principal.checklistVersao());
		plan.setSupervisor(supervisor);
		plan.setDataPrevista(request.dataPrevista());
		plan.setTurno(request.turno());
		plan.setLoteReferencia(textoOpcional(request.loteReferencia()));
		plan.setObservacoes(textoOpcional(request.observacoes()));
		plan.setStatus(StatusPlanejamentoPapeleira.RASCUNHO);
		plan.setAtivo(true);
		planejamentoRepository.save(plan);

		List<PlanejamentoPapeleiraServico> servicosSalvos = new ArrayList<>();
		for (ServicoChecklistResolvido item : servicosResolvidos) {
			PlanejamentoPapeleiraServico vinculo = new PlanejamentoPapeleiraServico();
			vinculo.setEmpresa(empresa);
			vinculo.setPlanejamento(plan);
			vinculo.setTipoServico(item.tipoServico());
			vinculo.setChecklistVersao(item.checklistVersao());
			planejamentoServicoRepository.save(vinculo);
			servicosSalvos.add(vinculo);
		}

		List<PapeleiraDemanda> criadas = new ArrayList<>();
		int ignoradasDuplicidade = 0;

		for (Papeleira papeleira : selecionadas) {
			for (ServicoChecklistResolvido item : servicosResolvidos) {
				boolean jaAtivaNoDia = demandaRepository.existsByEmpresaIdAndPapeleiraIdAndTipoServicoAndDataPrevistaAndStatusIn(
					empresaId,
					papeleira.getId(),
					item.tipoServico(),
					request.dataPrevista(),
					STATUS_ATIVOS_NO_DIA
				);
				if (jaAtivaNoDia) {
					ignoradasDuplicidade++;
					continue;
				}
				PapeleiraPlanoServico planoServico = planoRepository
					.findByEmpresaIdAndPapeleiraIdAndTipoServico(empresaId, papeleira.getId(), item.tipoServico())
					.filter(PapeleiraPlanoServico::isAtivo)
					.orElse(null);

				String chaveDedup = chaveDeduplicacao(plan.getId(), papeleira.getId(), item.tipoServico());
				if (demandaRepository.findByEmpresaIdAndChaveDeduplicacao(empresaId, chaveDedup).isPresent()) {
					ignoradasDuplicidade++;
					continue;
				}

				PapeleiraDemanda demanda = new PapeleiraDemanda();
				demanda.setEmpresa(empresa);
				demanda.setPlanejamento(plan);
				demanda.setEscala(escala);
				demanda.setPapeleira(papeleira);
				demanda.setPlanoServico(planoServico);
				demanda.setChecklistVersao(item.checklistVersao());
				demanda.setSupervisor(supervisor);
				demanda.setTipoServico(item.tipoServico());
				demanda.setDataPrevista(request.dataPrevista());
				demanda.setDataVencimento(planoServico != null ? planoServico.getProximoVencimento() : request.dataPrevista());
				demanda.setTurno(request.turno());
				demanda.setStatus(StatusDemandaPapeleira.PENDENTE);
				demanda.setChaveDeduplicacao(chaveDedup);
				demandaRepository.save(demanda);
				criadas.add(demanda);
			}
		}

		if (criadas.isEmpty()) {
			throw new ConflitoNegocioException(
				"Todas as papeleiras selecionadas já possuem demanda programada/em execução para esta data e serviço(s)"
			);
		}

		auditoriaService.registrar(
			empresa,
			"PLANEJAMENTO_PAPELEIRA_CRIADO",
			"PlanejamentoPapeleira",
			plan.getId(),
			payloadPlanejamento(plan, servicosSalvos, criadas.size(), ignoradasDuplicidade)
		);
		LOGGER.info(
			"Planejamento de papeleiras criado: id={}, empresaId={}, setorId={}, supervisorId={}, servicos={}, demandas={}, ignoradasDuplicidade={}",
			plan.getId(),
			empresaId,
			setor.getId(),
			supervisor.getId(),
			servicosSalvos.size(),
			criadas.size(),
			ignoradasDuplicidade
		);

		if (Boolean.TRUE.equals(request.publicarImediatamente())) {
			PlanejamentoPapeleiraResponse publicado = publicarPlanejamentoInterno(empresa, plan, servicosSalvos, criadas, usuarioId);
			return comIgnoradas(publicado, ignoradasDuplicidade);
		}

		int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
		return paraPlanejamentoResponse(plan, servicosSalvos, criadas, ignoradasDuplicidade, true, diasAvisoPadrao, hoje());
	}

	/**
	 * Publicação estritamente idempotente (WEB-14 / QA-06):
	 * reenviar a publicação de um planejamento já PUBLICADO retorna o estado consolidado
	 * sem criar nem duplicar nenhuma demanda.
	 */
	@Transactional
	public PlanejamentoPapeleiraResponse publicarPlanejamento(Long empresaId, Long planejamentoId, Long usuarioId) {
		Empresa empresa = empresaAtiva(empresaId);
		papeleiraService.garantirModuloHabilitado(empresaId);
		PlanejamentoPapeleira plan = buscarPlanejamentoEntidade(empresaId, planejamentoId);
		List<PlanejamentoPapeleiraServico> servicos = carregarServicosDoPlanejamento(empresaId, plan);
		List<PapeleiraDemanda> demandas = demandaRepository
			.findByEmpresaIdAndPlanejamentoIdOrderByPapeleiraCodigoAsc(empresaId, plan.getId());
		return publicarPlanejamentoInterno(empresa, plan, servicos, demandas, usuarioId);
	}

	private PlanejamentoPapeleiraResponse publicarPlanejamentoInterno(
		Empresa empresa,
		PlanejamentoPapeleira plan,
		List<PlanejamentoPapeleiraServico> servicos,
		List<PapeleiraDemanda> demandas,
		Long usuarioId
	) {
		int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresa.getId());
		LocalDate hoje = hoje();

		if (plan.getStatus() == StatusPlanejamentoPapeleira.PUBLICADO) {
			return paraPlanejamentoResponse(plan, servicos, demandas, 0, true, diasAvisoPadrao, hoje);
		}
		if (plan.getStatus() == StatusPlanejamentoPapeleira.CANCELADO
			|| plan.getStatus() == StatusPlanejamentoPapeleira.ENCERRADO) {
			throw new RegraNegocioException("Planejamento " + plan.getStatus() + " não pode ser publicado");
		}
		for (PlanejamentoPapeleiraServico srv : servicos) {
			if (srv.getChecklistVersao().getStatus() != StatusVersaoChecklist.PUBLICADA) {
				throw new RegraNegocioException(
					"Todas as versões de checklist vinculadas precisam estar PUBLICADAS antes de liberar o planejamento"
				);
			}
		}
		long elegiveis = demandas.stream()
			.filter(d -> d.getStatus() == StatusDemandaPapeleira.PENDENTE || d.getStatus() == StatusDemandaPapeleira.PROGRAMADA)
			.count();
		if (elegiveis == 0) {
			throw new RegraNegocioException("Planejamento sem demandas válidas não pode ser publicado");
		}

		Instant agora = Instant.now(clock);
		int promovidas = 0;
		for (PapeleiraDemanda demanda : demandas) {
			if (demanda.getStatus() == StatusDemandaPapeleira.PENDENTE) {
				demanda.setStatus(StatusDemandaPapeleira.PROGRAMADA);
				demandaRepository.save(demanda);
				promovidas++;
			}
		}

		Escala escala = plan.getEscala();
		if (escala != null && escala.isAtivo() && escala.getStatus() != StatusEscala.PUBLICADA) {
			escala.setStatus(StatusEscala.PUBLICADA);
			escala.setPublicadaEm(agora);
			escalaRepository.save(escala);
		}

		plan.setStatus(StatusPlanejamentoPapeleira.PUBLICADO);
		plan.setPublicadoEm(agora);
		plan.setPublicadoPorUsuarioId(usuarioId);
		planejamentoRepository.save(plan);

		Map<String, Object> payload = payloadPlanejamento(plan, servicos, demandas.size(), 0);
		payload.put("demandasPromovidasParaProgramada", promovidas);
		payload.put("publicadoPorUsuarioId", usuarioId);
		auditoriaService.registrar(empresa, "PLANEJAMENTO_PAPELEIRA_PUBLICADO", "PlanejamentoPapeleira", plan.getId(), payload);
		LOGGER.info(
			"Planejamento de papeleiras publicado: id={}, empresaId={}, demandasProgramadas={}",
			plan.getId(),
			empresa.getId(),
			promovidas
		);
		return paraPlanejamentoResponse(plan, servicos, demandas, 0, true, diasAvisoPadrao, hoje);
	}

	@Transactional
	public PlanejamentoPapeleiraResponse cancelarPlanejamento(
		Long empresaId,
		Long planejamentoId,
		String motivo,
		Long usuarioId
	) {
		Empresa empresa = empresaAtiva(empresaId);
		papeleiraService.garantirModuloHabilitado(empresaId);
		PlanejamentoPapeleira plan = buscarPlanejamentoEntidade(empresaId, planejamentoId);
		String motivoLimpo = textoOpcional(motivo);
		if (motivoLimpo == null) {
			throw new RegraNegocioException("Informe o motivo do cancelamento do planejamento");
		}
		List<PlanejamentoPapeleiraServico> servicos = carregarServicosDoPlanejamento(empresaId, plan);
		List<PapeleiraDemanda> demandas = demandaRepository
			.findByEmpresaIdAndPlanejamentoIdOrderByPapeleiraCodigoAsc(empresaId, plan.getId());
		int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
		if (plan.getStatus() == StatusPlanejamentoPapeleira.CANCELADO) {
			return paraPlanejamentoResponse(plan, servicos, demandas, 0, true, diasAvisoPadrao, hoje());
		}

		Instant agora = Instant.now(clock);
		int canceladas = 0;
		for (PapeleiraDemanda demanda : demandas) {
			if (demanda.getStatus() == StatusDemandaPapeleira.PENDENTE
				|| demanda.getStatus() == StatusDemandaPapeleira.PROGRAMADA) {
				demanda.setStatus(StatusDemandaPapeleira.CANCELADA);
				demanda.setMotivoCancelamento(motivoLimpo);
				demanda.setCanceladaEm(agora);
				demandaRepository.save(demanda);
				canceladas++;
			}
		}

		plan.setStatus(StatusPlanejamentoPapeleira.CANCELADO);
		plan.setMotivoCancelamento(motivoLimpo);
		plan.setCanceladoEm(agora);
		plan.setAtivo(false);
		planejamentoRepository.save(plan);

		Map<String, Object> payload = payloadPlanejamento(plan, servicos, demandas.size(), 0);
		payload.put("motivoCancelamento", motivoLimpo);
		payload.put("demandasCanceladas", canceladas);
		payload.put("usuarioId", usuarioId);
		auditoriaService.registrar(empresa, "PLANEJAMENTO_PAPELEIRA_CANCELADO", "PlanejamentoPapeleira", plan.getId(), payload);
		LOGGER.info(
			"Planejamento de papeleiras cancelado: id={}, empresaId={}, demandasCanceladas={}",
			plan.getId(),
			empresaId,
			canceladas
		);
		return paraPlanejamentoResponse(plan, servicos, demandas, 0, true, diasAvisoPadrao, hoje());
	}

	@Transactional(readOnly = true)
	public List<PapeleiraDemandaResponse> listarDemandas(
		Long empresaId,
		Long planejamentoId,
		Long setorId,
		Long papeleiraId,
		Long supervisorUsuarioId,
		TipoServicoPapeleira tipoServico,
		StatusDemandaPapeleira status,
		LocalDate dataInicio,
		LocalDate dataFim
	) {
		empresaService.buscarEntidade(empresaId);
		papeleiraService.garantirModuloHabilitado(empresaId);

		Specification<PapeleiraDemanda> spec = (root, query, cb) -> {
			List<Predicate> p = new ArrayList<>();
			p.add(cb.equal(root.get("empresa").get("id"), empresaId));
			if (planejamentoId != null) {
				p.add(cb.equal(root.get("planejamento").get("id"), planejamentoId));
			}
			if (setorId != null) {
				p.add(cb.equal(root.get("papeleira").get("setor").get("id"), setorId));
			}
			if (papeleiraId != null) {
				p.add(cb.equal(root.get("papeleira").get("id"), papeleiraId));
			}
			if (supervisorUsuarioId != null) {
				p.add(cb.equal(root.get("supervisor").get("id"), supervisorUsuarioId));
			}
			if (tipoServico != null) {
				p.add(cb.equal(root.get("tipoServico"), tipoServico));
			}
			if (status != null) {
				p.add(cb.equal(root.get("status"), status));
			}
			if (dataInicio != null) {
				p.add(cb.greaterThanOrEqualTo(root.get("dataPrevista"), dataInicio));
			}
			if (dataFim != null) {
				p.add(cb.lessThanOrEqualTo(root.get("dataPrevista"), dataFim));
			}
			return cb.and(p.toArray(new Predicate[0]));
		};

		Sort sort = Sort.by(
			Sort.Order.asc("dataPrevista"),
			Sort.Order.asc("papeleira.codigo"),
			Sort.Order.asc("tipoServico")
		);
		int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
		LocalDate hoje = hoje();
		return demandaRepository.findAll(spec, sort).stream()
			.map(d -> paraDemandaResponse(d, diasAvisoPadrao, hoje))
			.toList();
	}

	@Transactional(readOnly = true)
	public PapeleiraDemandaResponse buscarDemanda(Long empresaId, Long demandaId) {
		empresaService.buscarEntidade(empresaId);
		papeleiraService.garantirModuloHabilitado(empresaId);
		PapeleiraDemanda demanda = buscarDemandaEntidade(empresaId, demandaId);
		int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
		return paraDemandaResponse(demanda, diasAvisoPadrao, hoje());
	}

	@Transactional
	public PapeleiraDemandaResponse reprogramarDemanda(
		Long empresaId,
		Long demandaId,
		PapeleiraDemandaReprogramarRequest request,
		Long usuarioId
	) {
		Empresa empresa = empresaAtiva(empresaId);
		papeleiraService.garantirModuloHabilitado(empresaId);
		PapeleiraDemanda demanda = buscarDemandaEntidade(empresaId, demandaId);

		if (demanda.getStatus() == StatusDemandaPapeleira.CONCLUIDA
			|| demanda.getStatus() == StatusDemandaPapeleira.NAO_REALIZADA
			|| demanda.getStatus() == StatusDemandaPapeleira.CANCELADA) {
			throw new RegraNegocioException("Demanda com status " + demanda.getStatus() + " não pode ser reprogramada");
		}
		String motivoLimpo = textoOpcional(request.motivo());
		if (motivoLimpo == null) {
			throw new RegraNegocioException("Informe o motivo da reprogramação");
		}

		Usuario novoSupervisor = buscarSupervisorAtivo(empresaId, request.supervisorUsuarioId());

		Map<String, Object> antes = new LinkedHashMap<>();
		antes.put("dataPrevista", demanda.getDataPrevista().toString());
		antes.put("turno", demanda.getTurno().name());
		antes.put("supervisorUsuarioId", demanda.getSupervisor().getId());

		demanda.setDataPrevista(request.dataPrevista());
		demanda.setTurno(request.turno());
		demanda.setSupervisor(novoSupervisor);
		demanda.setMotivoReprogramacao(motivoLimpo);
		demanda.setReprogramadaEm(Instant.now(clock));
		demandaRepository.save(demanda);

		Map<String, Object> depois = new LinkedHashMap<>();
		depois.put("dataPrevista", demanda.getDataPrevista().toString());
		depois.put("turno", demanda.getTurno().name());
		depois.put("supervisorUsuarioId", demanda.getSupervisor().getId());

		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("papeleiraCodigo", demanda.getPapeleira().getCodigo());
		payload.put("tipoServico", demanda.getTipoServico().name());
		payload.put("motivo", motivoLimpo);
		payload.put("usuarioId", usuarioId);
		payload.put("antes", antes);
		payload.put("depois", depois);
		auditoriaService.registrar(empresa, "DEMANDA_PAPELEIRA_REPROGRAMADA", "PapeleiraDemanda", demanda.getId(), payload);
		LOGGER.info(
			"Demanda de papeleira reprogramada: id={}, empresaId={}, papeleira={}, novaData={}, supervisorId={}",
			demanda.getId(),
			empresaId,
			demanda.getPapeleira().getCodigo(),
			demanda.getDataPrevista(),
			novoSupervisor.getId()
		);

		int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
		return paraDemandaResponse(demanda, diasAvisoPadrao, hoje());
	}

	@Transactional
	public PapeleiraDemandaResponse cancelarDemanda(
		Long empresaId,
		Long demandaId,
		String motivo,
		Long usuarioId
	) {
		Empresa empresa = empresaAtiva(empresaId);
		papeleiraService.garantirModuloHabilitado(empresaId);
		PapeleiraDemanda demanda = buscarDemandaEntidade(empresaId, demandaId);

		int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
		if (demanda.getStatus() == StatusDemandaPapeleira.CANCELADA) {
			return paraDemandaResponse(demanda, diasAvisoPadrao, hoje());
		}
		if (demanda.getStatus() == StatusDemandaPapeleira.CONCLUIDA
			|| demanda.getStatus() == StatusDemandaPapeleira.NAO_REALIZADA) {
			throw new RegraNegocioException("Demanda já finalizada (" + demanda.getStatus() + ") não pode ser cancelada");
		}
		String motivoLimpo = textoOpcional(motivo);
		if (motivoLimpo == null) {
			throw new RegraNegocioException("Informe o motivo do cancelamento da demanda");
		}

		demanda.setStatus(StatusDemandaPapeleira.CANCELADA);
		demanda.setMotivoCancelamento(motivoLimpo);
		demanda.setCanceladaEm(Instant.now(clock));
		demandaRepository.save(demanda);

		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("papeleiraCodigo", demanda.getPapeleira().getCodigo());
		payload.put("tipoServico", demanda.getTipoServico().name());
		payload.put("planejamentoId", demanda.getPlanejamento().getId());
		payload.put("motivo", motivoLimpo);
		payload.put("usuarioId", usuarioId);
		auditoriaService.registrar(empresa, "DEMANDA_PAPELEIRA_CANCELADA", "PapeleiraDemanda", demanda.getId(), payload);
		LOGGER.info(
			"Demanda de papeleira cancelada: id={}, empresaId={}, papeleira={}",
			demanda.getId(),
			empresaId,
			demanda.getPapeleira().getCodigo()
		);
		return paraDemandaResponse(demanda, diasAvisoPadrao, hoje());
	}

	private List<ServicoChecklistResolvido> resolverServicosEChecklists(
		Long empresaId,
		PlanejamentoPapeleiraRequest request
	) {
		List<PlanejamentoServicoItemRequest> solicitados = new ArrayList<>();
		if (request.servicos() != null && !request.servicos().isEmpty()) {
			solicitados.addAll(request.servicos());
		} else if (request.tipoServico() != null) {
			solicitados.add(new PlanejamentoServicoItemRequest(request.tipoServico(), request.checklistVersaoId()));
		}
		if (solicitados.isEmpty()) {
			throw new RegraNegocioException("Selecione ao menos um serviço e checklist publicado para o planejamento");
		}

		Map<TipoServicoPapeleira, ServicoChecklistResolvido> porTipo = new LinkedHashMap<>();
		for (PlanejamentoServicoItemRequest item : solicitados) {
			if (item == null || item.tipoServico() == null) {
				throw new RegraNegocioException("Tipo de serviço obrigatório em cada item do planejamento");
			}
			if (porTipo.containsKey(item.tipoServico())) {
				throw new RegraNegocioException("Serviço duplicado no planejamento: " + item.tipoServico());
			}
			ChecklistVersao versao = resolverChecklistPublicado(empresaId, item.checklistVersaoId(), item.tipoServico());
			porTipo.put(item.tipoServico(), new ServicoChecklistResolvido(item.tipoServico(), versao));
		}
		return new ArrayList<>(porTipo.values());
	}

	private List<PlanejamentoPapeleiraServico> carregarServicosDoPlanejamento(
		Long empresaId,
		PlanejamentoPapeleira plan
	) {
		List<PlanejamentoPapeleiraServico> salvos = planejamentoServicoRepository
			.findByEmpresaIdAndPlanejamentoIdOrderByIdAsc(empresaId, plan.getId());
		if (!salvos.isEmpty()) {
			return salvos;
		}
		// Fallback retrocompatível para planejamentos criados antes da tabela filha.
		PlanejamentoPapeleiraServico principal = new PlanejamentoPapeleiraServico();
		principal.setEmpresa(plan.getEmpresa());
		principal.setPlanejamento(plan);
		principal.setTipoServico(plan.getTipoServico());
		principal.setChecklistVersao(plan.getChecklistVersao());
		return List.of(principal);
	}

	private Escala resolverOuCriarEscalaSemLutocar(
		Empresa empresa,
		Setor setor,
		Usuario supervisor,
		PlanejamentoPapeleiraRequest request
	) {
		if (request.escalaId() != null) {
			Escala escala = escalaRepository.findByIdAndEmpresaId(request.escalaId(), empresa.getId())
				.orElseThrow(() -> new RecursoNaoEncontradoException("Escala informada não encontrada"));
			if (!escala.isAtivo()) {
				throw new RegraNegocioException("Escala informada está cancelada");
			}
			if (!escala.getSetor().getId().equals(setor.getId())) {
				throw new RegraNegocioException("A escala informada pertence a outro setor");
			}
			return escala;
		}
		if (Boolean.FALSE.equals(request.criarEscalaAutomatica())) {
			return null;
		}

		// Cria escala leve do módulo COLETA_PAPELEIRAS: apenas supervisor + setor + data + turno (sem Lutocar).
		Escala escala = new Escala();
		escala.setEmpresa(empresa);
		escala.setTipo(TipoEscala.AVULSA);
		escala.setData(request.dataPrevista());
		escala.setTurno(request.turno());
		escala.setSetor(setor);
		escala.setSupervisor(supervisor);
		escala.setStatus(
			Boolean.TRUE.equals(request.publicarImediatamente()) ? StatusEscala.PUBLICADA : StatusEscala.RASCUNHO
		);
		if (escala.getStatus() == StatusEscala.PUBLICADA) {
			escala.setPublicadaEm(Instant.now(clock));
		}
		escala.setAtivo(true);
		escalaRepository.save(escala);
		return escala;
	}

	private List<Papeleira> resolverPapeleirasDoPlanejamento(
		Long empresaId,
		Setor setor,
		PlanejamentoPapeleiraRequest request,
		List<ServicoChecklistResolvido> servicos
	) {
		if (request.papeleiraIds() != null && !request.papeleiraIds().isEmpty()) {
			List<Long> idsUnicos = request.papeleiraIds().stream().distinct().toList();
			List<Papeleira> resultado = new ArrayList<>();
			for (Long id : idsUnicos) {
				Papeleira p = papeleiraRepository.findByIdAndEmpresaId(id, empresaId)
					.orElseThrow(() -> new RecursoNaoEncontradoException("Papeleira não encontrada: id=" + id));
				if (!p.isAtivo()) {
					throw new RegraNegocioException("A papeleira " + p.getCodigo() + " está inativa");
				}
				if (!p.getSetor().getId().equals(setor.getId())) {
					throw new RegraNegocioException("A papeleira " + p.getCodigo() + " pertence a outro setor");
				}
				resultado.add(p);
			}
			return resultado;
		}

		List<Papeleira> ativasDoSetor = papeleiraRepository
			.findByEmpresaIdAndSetorIdAndAtivoTrueOrderByCodigoAsc(empresaId, setor.getId());

		if (Boolean.TRUE.equals(request.somenteVencidasOuAVencer())) {
			int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
			LocalDate hoje = hoje();
			List<Papeleira> filtradas = new ArrayList<>();
			for (Papeleira p : ativasDoSetor) {
				boolean elegivelPorPrazo = false;
				for (ServicoChecklistResolvido srv : servicos) {
					PapeleiraPlanoServico plano = planoRepository
						.findByEmpresaIdAndPapeleiraIdAndTipoServico(empresaId, p.getId(), srv.tipoServico())
						.filter(PapeleiraPlanoServico::isAtivo)
						.orElse(null);
					if (plano == null) {
						continue;
					}
					int diasAviso = plano.getDiasAvisoPrevio() != null ? plano.getDiasAvisoPrevio() : diasAvisoPadrao;
					SituacaoPrazoPapeleira situacao = PapeleiraPlanoService.avaliarSituacaoPrazo(
						plano.getProximoVencimento(),
						diasAviso,
						hoje
					);
					if (situacao == SituacaoPrazoPapeleira.VENCIDA || situacao == SituacaoPrazoPapeleira.A_VENCER) {
						elegivelPorPrazo = true;
						break;
					}
				}
				if (elegivelPorPrazo) {
					filtradas.add(p);
				}
			}
			return filtradas;
		}

		return ativasDoSetor;
	}

	private List<Papeleira> resolverPapeleirasParaEscala(
		Long empresaId,
		Setor setor,
		ModoSelecaoPapeleira modo,
		Set<Long> papeleiraIdsSelecionadas,
		List<ServicoChecklistResolvido> servicos,
		LocalDate dataReferencia
	) {
		if (modo == ModoSelecaoPapeleira.MANUAL && papeleiraIdsSelecionadas != null && !papeleiraIdsSelecionadas.isEmpty()) {
			List<Papeleira> resultado = new ArrayList<>();
			for (Long id : papeleiraIdsSelecionadas) {
				papeleiraRepository.findByIdAndEmpresaId(id, empresaId)
					.filter(Papeleira::isAtivo)
					.filter(p -> p.getSetor().getId().equals(setor.getId()))
					.ifPresent(resultado::add);
			}
			return resultado;
		}

		List<Papeleira> ativasDoSetor = papeleiraRepository
			.findByEmpresaIdAndSetorIdAndAtivoTrueOrderByCodigoAsc(empresaId, setor.getId());

		if (modo == ModoSelecaoPapeleira.VENCIDAS_A_VENCER) {
			int diasAvisoPadrao = parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
			LocalDate ref = dataReferencia != null ? dataReferencia : hoje();
			List<Papeleira> filtradas = new ArrayList<>();
			for (Papeleira p : ativasDoSetor) {
				boolean elegivelPorPrazo = false;
				for (ServicoChecklistResolvido srv : servicos) {
					PapeleiraPlanoServico plano = planoRepository
						.findByEmpresaIdAndPapeleiraIdAndTipoServico(empresaId, p.getId(), srv.tipoServico())
						.filter(PapeleiraPlanoServico::isAtivo)
						.orElse(null);
					if (plano == null) {
						continue;
					}
					int diasAviso = plano.getDiasAvisoPrevio() != null ? plano.getDiasAvisoPrevio() : diasAvisoPadrao;
					SituacaoPrazoPapeleira situacao = PapeleiraPlanoService.avaliarSituacaoPrazo(
						plano.getProximoVencimento(),
						diasAviso,
						ref
					);
					if (situacao == SituacaoPrazoPapeleira.VENCIDA || situacao == SituacaoPrazoPapeleira.A_VENCER) {
						elegivelPorPrazo = true;
						break;
					}
				}
				if (elegivelPorPrazo) {
					filtradas.add(p);
				}
			}
			return filtradas;
		}

		return ativasDoSetor;
	}

	private ChecklistVersao resolverChecklistPublicado(
		Long empresaId,
		Long checklistVersaoId,
		TipoServicoPapeleira tipoServico
	) {
		if (checklistVersaoId != null) {
			ChecklistVersao versao = checklistVersaoRepository.findByIdAndEmpresaIdComItens(checklistVersaoId, empresaId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Versão de checklist não encontrada"));
			if (versao.getStatus() != StatusVersaoChecklist.PUBLICADA) {
				throw new RegraNegocioException(
					"Somente uma versão PUBLICADA do checklist pode ser vinculada ao planejamento"
				);
			}
			if (versao.getModelo() != null
				&& versao.getModelo().getTipoServico() != null
				&& versao.getModelo().getTipoServico() != tipoServico) {
				throw new RegraNegocioException(
					"O checklist selecionado (" + versao.getModelo().getNome() + ") pertence ao serviço "
						+ versao.getModelo().getTipoServico() + " e não a " + tipoServico
				);
			}
			return versao;
		}
		List<ChecklistVersao> publicadas = checklistVersaoRepository.findPublicadasPorEmpresaETipo(empresaId, tipoServico);
		if (publicadas.isEmpty()) {
			throw new RegraNegocioException(
				"Nenhum checklist publicado encontrado para " + tipoServico
					+ ". Publique uma versão em Papeleiras → Configurações → Checklists primeiro."
			);
		}
		return publicadas.get(0);
	}

	private Setor validarSetorPapeleiras(Long empresaId, Long setorId) {
		Setor setor = setorService.buscarEntidade(empresaId, setorId);
		if (!setor.isAtivo()) {
			throw new RegraNegocioException("Setor selecionado está inativo");
		}
		if (setor.getModulo() == null
			|| !PapeleiraService.CODIGO_MODULO.equalsIgnoreCase(setor.getModulo().getCodigo())) {
			throw new RegraNegocioException("O setor selecionado não pertence ao módulo Coleta de Papeleiras");
		}
		return setor;
	}

	private Usuario buscarSupervisorAtivo(Long empresaId, Long usuarioId) {
		Usuario supervisor = usuarioRepository.findByIdAndEmpresaId(usuarioId, empresaId)
			.orElseThrow(() -> new RecursoNaoEncontradoException("Supervisor não encontrado"));
		if (!supervisor.isAtivo()) {
			throw new RegraNegocioException("Supervisor selecionado está inativo");
		}
		return supervisor;
	}

	private PlanejamentoPapeleira buscarPlanejamentoEntidade(Long empresaId, Long id) {
		return planejamentoRepository.findByIdAndEmpresaId(id, empresaId)
			.orElseThrow(() -> new RecursoNaoEncontradoException("Planejamento de papeleiras não encontrado"));
	}

	private PapeleiraDemanda buscarDemandaEntidade(Long empresaId, Long id) {
		return demandaRepository.findByIdAndEmpresaId(id, empresaId)
			.orElseThrow(() -> new RecursoNaoEncontradoException("Demanda de papeleira não encontrada"));
	}

	private Empresa empresaAtiva(Long empresaId) {
		Empresa empresa = empresaService.buscarEntidade(empresaId);
		if (!empresa.isAtivo()) {
			throw new RegraNegocioException("Empresa inativa");
		}
		return empresa;
	}

	private LocalDate hoje() {
		return LocalDate.now(clock);
	}

	static String chaveDeduplicacao(Long planejamentoId, Long papeleiraId, TipoServicoPapeleira tipoServico) {
		return "plan:" + planejamentoId + ":pap:" + papeleiraId + ":srv:" + tipoServico.name();
	}

	private static String textoOpcional(String valor) {
		if (valor == null || valor.isBlank()) {
			return null;
		}
		return valor.trim();
	}

	private Map<String, Object> payloadPlanejamento(
		PlanejamentoPapeleira plan,
		List<PlanejamentoPapeleiraServico> servicos,
		int totalDemandas,
		int ignoradas
	) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("titulo", plan.getTitulo());
		map.put("setorId", plan.getSetor().getId());
		map.put("escalaId", plan.getEscala() == null ? null : plan.getEscala().getId());
		map.put("tipoServico", plan.getTipoServico().name());
		map.put("servicos", servicos.stream().map(s -> Map.of(
			"tipoServico", s.getTipoServico().name(),
			"checklistVersaoId", s.getChecklistVersao().getId()
		)).toList());
		map.put("supervisorUsuarioId", plan.getSupervisor().getId());
		map.put("dataPrevista", plan.getDataPrevista().toString());
		map.put("turno", plan.getTurno().name());
		map.put("status", plan.getStatus().name());
		map.put("totalDemandas", totalDemandas);
		map.put("ignoradasDuplicidade", ignoradas);
		return map;
	}

	private PlanejamentoPapeleiraResponse paraPlanejamentoResponse(
		PlanejamentoPapeleira plan,
		List<PlanejamentoPapeleiraServico> servicos,
		List<PapeleiraDemanda> demandas,
		int ignoradasDuplicidade,
		boolean incluirListaDemandas,
		int diasAvisoPadrao,
		LocalDate hoje
	) {
		int pendentes = 0;
		int programadas = 0;
		int emExecucao = 0;
		int concluidas = 0;
		int naoRealizadas = 0;
		int canceladas = 0;
		for (PapeleiraDemanda d : demandas) {
			switch (d.getStatus()) {
				case PENDENTE -> pendentes++;
				case PROGRAMADA -> programadas++;
				case EM_EXECUCAO -> emExecucao++;
				case CONCLUIDA -> concluidas++;
				case NAO_REALIZADA -> naoRealizadas++;
				case CANCELADA -> canceladas++;
			}
		}
		ChecklistVersao versaoPrincipal = plan.getChecklistVersao();
		List<PlanejamentoServicoItemResponse> servicosResponse = servicos.stream()
			.map(s -> {
				ChecklistVersao v = s.getChecklistVersao();
				return new PlanejamentoServicoItemResponse(
					s.getTipoServico(),
					v.getId(),
					v.getModelo().getId(),
					v.getModelo().getCodigo(),
					v.getModelo().getNome(),
					v.getNumeroVersao()
				);
			})
			.toList();
		List<PapeleiraDemandaResponse> itens = incluirListaDemandas
			? demandas.stream().map(d -> paraDemandaResponse(d, diasAvisoPadrao, hoje)).toList()
			: List.of();
		return new PlanejamentoPapeleiraResponse(
			plan.getId(),
			plan.getTitulo(),
			plan.getSetor().getId(),
			plan.getSetor().getNome(),
			plan.getSetor().getCodigo(),
			plan.getEscala() == null ? null : plan.getEscala().getId(),
			plan.getTipoServico(),
			versaoPrincipal.getId(),
			versaoPrincipal.getModelo().getId(),
			versaoPrincipal.getModelo().getCodigo(),
			versaoPrincipal.getModelo().getNome(),
			versaoPrincipal.getNumeroVersao(),
			servicosResponse,
			plan.getSupervisor().getId(),
			plan.getSupervisor().getNome(),
			plan.getDataPrevista(),
			plan.getTurno(),
			plan.getLoteReferencia(),
			plan.getObservacoes(),
			plan.getStatus(),
			plan.getPublicadoEm(),
			plan.getPublicadoPorUsuarioId(),
			plan.getMotivoCancelamento(),
			plan.getCanceladoEm(),
			demandas.size(),
			pendentes,
			programadas,
			emExecucao,
			concluidas,
			naoRealizadas,
			canceladas,
			ignoradasDuplicidade,
			itens
		);
	}

	private static PlanejamentoPapeleiraResponse comIgnoradas(PlanejamentoPapeleiraResponse base, int ignoradas) {
		return new PlanejamentoPapeleiraResponse(
			base.id(),
			base.titulo(),
			base.setorId(),
			base.setorNome(),
			base.setorCodigo(),
			base.escalaId(),
			base.tipoServico(),
			base.checklistVersaoId(),
			base.checklistModeloId(),
			base.checklistModeloCodigo(),
			base.checklistModeloNome(),
			base.checklistNumeroVersao(),
			base.servicos(),
			base.supervisorUsuarioId(),
			base.supervisorNome(),
			base.dataPrevista(),
			base.turno(),
			base.loteReferencia(),
			base.observacoes(),
			base.status(),
			base.publicadoEm(),
			base.publicadoPorUsuarioId(),
			base.motivoCancelamento(),
			base.canceladoEm(),
			base.totalDemandas(),
			base.demandasPendentes(),
			base.demandasProgramadas(),
			base.demandasEmExecucao(),
			base.demandasConcluidas(),
			base.demandasNaoRealizadas(),
			base.demandasCanceladas(),
			ignoradas,
			base.demandas()
		);
	}

	private PapeleiraDemandaResponse paraDemandaResponse(
		PapeleiraDemanda demanda,
		int diasAvisoPadrao,
		LocalDate hoje
	) {
		Papeleira p = demanda.getPapeleira();
		ChecklistVersao versao = demanda.getChecklistVersao();
		int diasAviso = demanda.getPlanoServico() != null && demanda.getPlanoServico().getDiasAvisoPrevio() != null
			? demanda.getPlanoServico().getDiasAvisoPrevio()
			: diasAvisoPadrao;
		SituacaoPrazoPapeleira situacao = PapeleiraPlanoService.avaliarSituacaoPrazo(
			demanda.getDataVencimento(),
			diasAviso,
			hoje
		);
		return new PapeleiraDemandaResponse(
			demanda.getId(),
			demanda.getPlanejamento().getId(),
			demanda.getPlanejamento().getTitulo(),
			demanda.getEscala() == null ? null : demanda.getEscala().getId(),
			p.getId(),
			p.getCodigo(),
			p.getEndereco(),
			p.getBairro(),
			p.getGeom().getY(),
			p.getGeom().getX(),
			p.getCondicaoFisica(),
			p.getSetor().getId(),
			p.getSetor().getNome(),
			demanda.getPlanoServico() == null ? null : demanda.getPlanoServico().getId(),
			versao.getId(),
			versao.getModelo().getId(),
			versao.getModelo().getNome(),
			versao.getNumeroVersao(),
			demanda.getSupervisor().getId(),
			demanda.getSupervisor().getNome(),
			demanda.getTipoServico(),
			demanda.getDataPrevista(),
			demanda.getDataVencimento(),
			situacao,
			demanda.getTurno(),
			demanda.getStatus(),
			demanda.getMotivoReprogramacao(),
			demanda.getReprogramadaEm(),
			demanda.getMotivoCancelamento(),
			demanda.getCanceladaEm(),
			demanda.getConcluidaEm()
		);
	}
}
