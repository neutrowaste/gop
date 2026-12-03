package br.com.gop.services;

import br.com.gop.models.Empresa;
import br.com.gop.models.Papeleira;
import br.com.gop.models.PapeleiraAlertaResponse;
import br.com.gop.models.PapeleiraPlanoLoteResponse;
import br.com.gop.models.PapeleiraPlanoLoteSetorRequest;
import br.com.gop.models.PapeleiraPlanoRequest;
import br.com.gop.models.PapeleiraPlanoResponse;
import br.com.gop.models.PapeleiraPlanoServico;
import br.com.gop.models.RegraCicloPapeleira;
import br.com.gop.models.Setor;
import br.com.gop.models.SituacaoPrazoPapeleira;
import br.com.gop.models.TipoServicoPapeleira;
import br.com.gop.repositories.PapeleiraPlanoServicoRepository;
import br.com.gop.repositories.PapeleiraRepository;
import jakarta.persistence.criteria.Join;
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
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Planos de serviço, periodicidade, cálculo de vencimento e alertas das Papeleiras (PAP-001 WEB-06/07/10).
 */
@Service
@Profile("postgres")
public class PapeleiraPlanoService {

	private static final ZoneId FUSO_OPERACIONAL = ZoneId.of("America/Sao_Paulo");
	private static final Logger LOGGER = LoggerFactory.getLogger(PapeleiraPlanoService.class);

	private final EmpresaService empresaService;
	private final SetorService setorService;
	private final PapeleiraService papeleiraService;
	private final ParametroEmpresaService parametroEmpresaService;
	private final PapeleiraRepository papeleiraRepository;
	private final PapeleiraPlanoServicoRepository planoRepository;
	private final AuditoriaService auditoriaService;
	private final Clock clock;

	@Autowired
	public PapeleiraPlanoService(
		EmpresaService empresaService,
		SetorService setorService,
		PapeleiraService papeleiraService,
		ParametroEmpresaService parametroEmpresaService,
		PapeleiraRepository papeleiraRepository,
		PapeleiraPlanoServicoRepository planoRepository,
		AuditoriaService auditoriaService
	) {
		this(
			empresaService,
			setorService,
			papeleiraService,
			parametroEmpresaService,
			papeleiraRepository,
			planoRepository,
			auditoriaService,
			Clock.system(FUSO_OPERACIONAL)
		);
	}

	PapeleiraPlanoService(
		EmpresaService empresaService,
		SetorService setorService,
		PapeleiraService papeleiraService,
		ParametroEmpresaService parametroEmpresaService,
		PapeleiraRepository papeleiraRepository,
		PapeleiraPlanoServicoRepository planoRepository,
		AuditoriaService auditoriaService,
		Clock clock
	) {
		this.empresaService = empresaService;
		this.setorService = setorService;
		this.papeleiraService = papeleiraService;
		this.parametroEmpresaService = parametroEmpresaService;
		this.papeleiraRepository = papeleiraRepository;
		this.planoRepository = planoRepository;
		this.auditoriaService = auditoriaService;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<PapeleiraPlanoResponse> listar(
		Long empresaId,
		Long setorId,
		Long papeleiraId,
		TipoServicoPapeleira tipoServico,
		Boolean somenteAtivos,
		LocalDate dataReferencia
	) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		empresaService.buscarEntidade(empresaId);
		LocalDate ref = dataReferencia != null ? dataReferencia : hoje();
		boolean apenasAtivos = Boolean.TRUE.equals(somenteAtivos);

		Specification<PapeleiraPlanoServico> spec = comFiltros(empresaId, setorId, papeleiraId, tipoServico, apenasAtivos);
		Sort sort = Sort.by(Sort.Order.asc("proximoVencimento"), Sort.Order.asc("id"));
		return planoRepository.findAll(spec, sort)
			.stream()
			.map(plano -> paraResponse(plano, ref))
			.toList();
	}

	@Transactional
	public PapeleiraPlanoResponse salvarIndividual(Long empresaId, PapeleiraPlanoRequest request) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		Papeleira papeleira = papeleiraService.buscarEntidade(empresaId, request.papeleiraId());
		if (!papeleira.isAtivo()) {
			throw new RegraNegocioException("Papeleira inativa não pode receber nova programação de frequência");
		}
		validarVigencia(request.vigenciaInicio(), request.vigenciaFim());
		int diasAviso = resolverDiasAviso(empresaId, request.diasAvisoPrevio());

		Optional<PapeleiraPlanoServico> existente = planoRepository
			.findByEmpresaIdAndPapeleiraIdAndTipoServico(empresaId, papeleira.getId(), request.tipoServico());

		boolean novo = existente.isEmpty();
		PapeleiraPlanoServico plano = existente.orElseGet(() -> {
			PapeleiraPlanoServico criado = new PapeleiraPlanoServico();
			criado.setEmpresa(empresa);
			criado.setPapeleira(papeleira);
			criado.setTipoServico(request.tipoServico());
			return criado;
		});

		aplicarConfiguracao(
			plano,
			request.regraCiclo(),
			request.periodicidadeDias(),
			request.vigenciaInicio(),
			request.vigenciaFim(),
			diasAviso,
			"INDIVIDUAL",
			request.ativo() == null || request.ativo()
		);
		planoRepository.save(plano);

		auditoriaService.registrar(
			empresa,
			novo ? "PAPELEIRA_PLANO_CRIADO" : "PAPELEIRA_PLANO_ATUALIZADO",
			"PapeleiraPlanoServico",
			plano.getId(),
			payloadAuditoria(plano)
		);
		LOGGER.info(
			"Plano de papeleira salvo: id={}, empresaId={}, papeleiraId={}, servico={}, periodicidade={}d",
			plano.getId(), empresaId, papeleira.getId(), plano.getTipoServico(), plano.getPeriodicidadeDias()
		);
		return paraResponse(plano, hoje());
	}

	@Transactional
	public PapeleiraPlanoResponse atualizar(Long empresaId, Long id, PapeleiraPlanoRequest request) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		PapeleiraPlanoServico plano = buscarEntidade(empresaId, id);
		validarVigencia(request.vigenciaInicio(), request.vigenciaFim());
		int diasAviso = resolverDiasAviso(empresaId, request.diasAvisoPrevio());

		aplicarConfiguracao(
			plano,
			request.regraCiclo(),
			request.periodicidadeDias(),
			request.vigenciaInicio(),
			request.vigenciaFim(),
			diasAviso,
			"INDIVIDUAL",
			request.ativo() == null ? plano.isAtivo() : request.ativo()
		);
		planoRepository.save(plano);

		auditoriaService.registrar(
			empresa,
			"PAPELEIRA_PLANO_ATUALIZADO",
			"PapeleiraPlanoServico",
			plano.getId(),
			payloadAuditoria(plano)
		);
		return paraResponse(plano, hoje());
	}

	@Transactional
	public void desativar(Long empresaId, Long id) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		PapeleiraPlanoServico plano = buscarEntidade(empresaId, id);
		plano.setAtivo(false);
		planoRepository.save(plano);

		auditoriaService.registrar(
			empresa,
			"PAPELEIRA_PLANO_DESATIVADO",
			"PapeleiraPlanoServico",
			id,
			payloadAuditoria(plano)
		);
		LOGGER.info("Plano de papeleira desativado: id={}, empresaId={}", id, empresaId);
	}

	@Transactional
	public PapeleiraPlanoLoteResponse aplicarEmLotePorSetor(Long empresaId, PapeleiraPlanoLoteSetorRequest request) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		Setor setor = setorService.buscarEntidade(empresaId, request.setorId());
		if (setor.getModulo() == null || !PapeleiraService.CODIGO_MODULO.equalsIgnoreCase(setor.getModulo().getCodigo())) {
			throw new RegraNegocioException("Selecione um setor vinculado ao serviço Coleta de Papeleiras");
		}
		validarVigencia(request.vigenciaInicio(), request.vigenciaFim());
		int diasAviso = resolverDiasAviso(empresaId, request.diasAvisoPrevio());
		boolean sobrescrever = Boolean.TRUE.equals(request.sobrescreverExistentes());

		List<Papeleira> papeleiras = papeleiraRepository
			.findByEmpresaIdAndSetorIdAndAtivoTrueOrderByCodigoAsc(empresaId, setor.getId());
		int criados = 0;
		int atualizados = 0;
		int ignorados = 0;

		for (Papeleira papeleira : papeleiras) {
			Optional<PapeleiraPlanoServico> existente = planoRepository
				.findByEmpresaIdAndPapeleiraIdAndTipoServico(empresaId, papeleira.getId(), request.tipoServico());
			if (existente.isPresent() && !sobrescrever) {
				ignorados++;
				continue;
			}
			boolean novo = existente.isEmpty();
			PapeleiraPlanoServico plano = existente.orElseGet(() -> {
				PapeleiraPlanoServico criado = new PapeleiraPlanoServico();
				criado.setEmpresa(empresa);
				criado.setPapeleira(papeleira);
				criado.setTipoServico(request.tipoServico());
				return criado;
			});
			aplicarConfiguracao(
				plano,
				request.regraCiclo(),
				request.periodicidadeDias(),
				request.vigenciaInicio(),
				request.vigenciaFim(),
				diasAviso,
				"LOTE_SETOR",
				true
			);
			planoRepository.save(plano);
			if (novo) {
				criados++;
			} else {
				atualizados++;
			}
		}

		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("setorId", setor.getId());
		payload.put("tipoServico", request.tipoServico().name());
		payload.put("regraCiclo", request.regraCiclo().name());
		payload.put("periodicidadeDias", request.periodicidadeDias());
		payload.put("sobrescreverExistentes", sobrescrever);
		payload.put("criados", criados);
		payload.put("atualizados", atualizados);
		payload.put("ignorados", ignorados);
		auditoriaService.registrar(empresa, "PAPELEIRA_PLANO_APLICADO_SETOR", "Setor", setor.getId(), payload);

		LOGGER.info(
			"Plano aplicado em lote no setor: empresaId={}, setorId={}, servico={}, criados={}, atualizados={}, ignorados={}",
			empresaId, setor.getId(), request.tipoServico(), criados, atualizados, ignorados
		);
		return new PapeleiraPlanoLoteResponse(
			setor.getId(),
			setor.getNome(),
			papeleiras.size(),
			criados,
			atualizados,
			ignorados
		);
	}

	@Transactional(readOnly = true)
	public List<PapeleiraAlertaResponse> listarAlertas(
		Long empresaId,
		Long setorId,
		TipoServicoPapeleira tipoServico,
		LocalDate dataReferencia
	) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		empresaService.buscarEntidade(empresaId);
		LocalDate ref = dataReferencia != null ? dataReferencia : hoje();
		String destinatarios = parametroEmpresaService.papeleiraDestinatariosAlerta(empresaId);

		Specification<PapeleiraPlanoServico> spec = comFiltros(empresaId, setorId, null, tipoServico, true);
		List<PapeleiraPlanoServico> planos = planoRepository.findAll(spec);

		return planos.stream()
			.filter(plano -> vigenciaAtivaNaData(plano, ref))
			.map(plano -> {
				SituacaoPrazoPapeleira situacao = avaliarSituacaoPrazo(
					plano.getProximoVencimento(),
					plano.getDiasAvisoPrevio(),
					ref
				);
				if (situacao != SituacaoPrazoPapeleira.VENCIDA && situacao != SituacaoPrazoPapeleira.A_VENCER) {
					return null;
				}
				long dias = ChronoUnit.DAYS.between(ref, plano.getProximoVencimento());
				boolean jaEnviado = plano.getUltimoAvisoVencimentoRef() != null
					&& plano.getUltimoAvisoVencimentoRef().equals(plano.getProximoVencimento());
				Papeleira pap = plano.getPapeleira();
				Setor setor = pap.getSetor();
				return new PapeleiraAlertaResponse(
					plano.getId(),
					pap.getId(),
					pap.getCodigo(),
					setor.getId(),
					setor.getNome(),
					plano.getTipoServico(),
					plano.getProximoVencimento(),
					situacao,
					dias,
					jaEnviado,
					plano.getUltimoAvisoEnviadoEm(),
					destinatarios
				);
			})
			.filter(alerta -> alerta != null)
			.sorted(Comparator.comparing(PapeleiraAlertaResponse::diasParaVencimento)
				.thenComparing(PapeleiraAlertaResponse::papeleiraCodigo))
			.toList();
	}

	/**
	 * Registra envio de alerta de vencimento/atraso de forma idempotente no ciclo (WEB-10 / RN-PAP-11).
	 */
	@Transactional
	public PapeleiraAlertaResponse registrarEnvioAviso(Long empresaId, Long planoId) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		PapeleiraPlanoServico plano = buscarEntidade(empresaId, planoId);
		LocalDate ref = hoje();
		if (plano.getProximoVencimento() == null) {
			throw new RegraNegocioException("Plano sem data de vencimento calculada");
		}

		boolean jaEnviado = plano.getUltimoAvisoVencimentoRef() != null
			&& plano.getUltimoAvisoVencimentoRef().equals(plano.getProximoVencimento());
		if (!jaEnviado) {
			plano.setUltimoAvisoEnviadoEm(Instant.now(clock));
			plano.setUltimoAvisoVencimentoRef(plano.getProximoVencimento());
			planoRepository.save(plano);

			Map<String, Object> payload = new LinkedHashMap<>();
			payload.put("papeleiraId", plano.getPapeleira().getId());
			payload.put("tipoServico", plano.getTipoServico().name());
			payload.put("vencimentoRef", plano.getProximoVencimento().toString());
			auditoriaService.registrar(empresa, "PAPELEIRA_ALERTA_REGISTRADO", "PapeleiraPlanoServico", planoId, payload);
		}

		SituacaoPrazoPapeleira situacao = avaliarSituacaoPrazo(
			plano.getProximoVencimento(),
			plano.getDiasAvisoPrevio(),
			ref
		);
		long dias = ChronoUnit.DAYS.between(ref, plano.getProximoVencimento());
		Papeleira pap = plano.getPapeleira();
		return new PapeleiraAlertaResponse(
			plano.getId(),
			pap.getId(),
			pap.getCodigo(),
			pap.getSetor().getId(),
			pap.getSetor().getNome(),
			plano.getTipoServico(),
			plano.getProximoVencimento(),
			situacao,
			dias,
			true,
			plano.getUltimoAvisoEnviadoEm(),
			parametroEmpresaService.papeleiraDestinatariosAlerta(empresaId)
		);
	}

	/**
	 * Atualiza a referência de vencimento somente após execução válida (RN-PAP-06).
	 */
	public static void registrarExecucaoValida(PapeleiraPlanoServico plano, LocalDate dataExecucaoValida) {
		if (dataExecucaoValida == null) {
			return;
		}
		if (plano.getUltimaExecucaoValidaEm() == null || dataExecucaoValida.isAfter(plano.getUltimaExecucaoValidaEm())) {
			plano.setUltimaExecucaoValidaEm(dataExecucaoValida);
		}
		plano.setProximoVencimento(calcularProximoVencimento(
			plano.getRegraCiclo(),
			plano.getPeriodicidadeDias(),
			plano.getVigenciaInicio(),
			plano.getUltimaExecucaoValidaEm()
		));
	}

	public static LocalDate calcularProximoVencimento(
		RegraCicloPapeleira regraCiclo,
		int periodicidadeDias,
		LocalDate vigenciaInicio,
		LocalDate ultimaExecucaoValida
	) {
		if (vigenciaInicio == null || periodicidadeDias < 1) {
			return null;
		}
		if (ultimaExecucaoValida == null) {
			return vigenciaInicio;
		}
		if (regraCiclo == RegraCicloPapeleira.CICLO_FIXO) {
			if (ultimaExecucaoValida.isBefore(vigenciaInicio)) {
				return vigenciaInicio;
			}
			long diasDecorridos = ChronoUnit.DAYS.between(vigenciaInicio, ultimaExecucaoValida);
			long ciclosConcluidos = (diasDecorridos / periodicidadeDias) + 1;
			return vigenciaInicio.plusDays(ciclosConcluidos * periodicidadeDias);
		}
		return ultimaExecucaoValida.plusDays(periodicidadeDias);
	}

	public static SituacaoPrazoPapeleira avaliarSituacaoPrazo(
		LocalDate proximoVencimento,
		int diasAvisoPrevio,
		LocalDate referencia
	) {
		if (proximoVencimento == null) {
			return SituacaoPrazoPapeleira.SEM_PROGRAMACAO;
		}
		if (referencia.isAfter(proximoVencimento)) {
			return SituacaoPrazoPapeleira.VENCIDA;
		}
		LocalDate inicioAviso = proximoVencimento.minusDays(Math.max(0, diasAvisoPrevio));
		if (!referencia.isBefore(inicioAviso)) {
			return SituacaoPrazoPapeleira.A_VENCER;
		}
		return SituacaoPrazoPapeleira.NO_PRAZO;
	}

	@Transactional(readOnly = true)
	public PapeleiraPlanoServico buscarEntidade(Long empresaId, Long id) {
		return planoRepository.findByIdAndEmpresaId(id, empresaId)
			.orElseThrow(() -> new RecursoNaoEncontradoException("Plano de serviço da papeleira não encontrado"));
	}

	private Specification<PapeleiraPlanoServico> comFiltros(
		Long empresaId,
		Long setorId,
		Long papeleiraId,
		TipoServicoPapeleira tipoServico,
		boolean apenasAtivos
	) {
		return (root, query, cb) -> {
			List<Predicate> predicados = new ArrayList<>();
			predicados.add(cb.equal(root.get("empresa").get("id"), empresaId));
			Join<Object, Object> papJoin = root.join("papeleira");
			if (setorId != null) {
				predicados.add(cb.equal(papJoin.get("setor").get("id"), setorId));
			}
			if (papeleiraId != null) {
				predicados.add(cb.equal(papJoin.get("id"), papeleiraId));
			}
			if (tipoServico != null) {
				predicados.add(cb.equal(root.get("tipoServico"), tipoServico));
			}
			if (apenasAtivos) {
				predicados.add(cb.isTrue(root.get("ativo")));
				predicados.add(cb.isTrue(papJoin.get("ativo")));
			}
			return cb.and(predicados.toArray(new Predicate[0]));
		};
	}

	private void aplicarConfiguracao(
		PapeleiraPlanoServico plano,
		RegraCicloPapeleira regraCiclo,
		int periodicidadeDias,
		LocalDate vigenciaInicio,
		LocalDate vigenciaFim,
		int diasAvisoPrevio,
		String origemConfiguracao,
		boolean ativo
	) {
		plano.setRegraCiclo(regraCiclo);
		plano.setPeriodicidadeDias(periodicidadeDias);
		plano.setVigenciaInicio(vigenciaInicio);
		plano.setVigenciaFim(vigenciaFim);
		plano.setDiasAvisoPrevio(diasAvisoPrevio);
		plano.setOrigemConfiguracao(origemConfiguracao);
		plano.setAtivo(ativo);
		plano.setProximoVencimento(calcularProximoVencimento(
			regraCiclo,
			periodicidadeDias,
			vigenciaInicio,
			plano.getUltimaExecucaoValidaEm()
		));
	}

	private int resolverDiasAviso(Long empresaId, Integer informado) {
		if (informado != null) {
			return informado;
		}
		return parametroEmpresaService.papeleiraDiasAvisoVencimento(empresaId);
	}

	private static void validarVigencia(LocalDate inicio, LocalDate fim) {
		if (fim != null && fim.isBefore(inicio)) {
			throw new RegraNegocioException("Data final de vigência não pode ser anterior ao início");
		}
	}

	private static boolean vigenciaAtivaNaData(PapeleiraPlanoServico plano, LocalDate data) {
		return plano.getVigenciaFim() == null || !data.isAfter(plano.getVigenciaFim());
	}

	private LocalDate hoje() {
		return LocalDate.now(clock);
	}

	private Empresa empresaAtiva(Long empresaId) {
		Empresa empresa = empresaService.buscarEntidade(empresaId);
		if (!empresa.isAtivo()) {
			throw new RegraNegocioException("Empresa inativa");
		}
		return empresa;
	}

	private Map<String, Object> payloadAuditoria(PapeleiraPlanoServico plano) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("papeleiraId", plano.getPapeleira().getId());
		payload.put("tipoServico", plano.getTipoServico().name());
		payload.put("regraCiclo", plano.getRegraCiclo().name());
		payload.put("periodicidadeDias", plano.getPeriodicidadeDias());
		payload.put("vigenciaInicio", plano.getVigenciaInicio().toString());
		payload.put("origemConfiguracao", plano.getOrigemConfiguracao());
		payload.put("proximoVencimento", plano.getProximoVencimento() == null ? null : plano.getProximoVencimento().toString());
		payload.put("ativo", plano.isAtivo());
		return payload;
	}

	private PapeleiraPlanoResponse paraResponse(PapeleiraPlanoServico plano, LocalDate ref) {
		Papeleira pap = plano.getPapeleira();
		Setor setor = pap.getSetor();
		SituacaoPrazoPapeleira situacao = plano.isAtivo() && pap.isAtivo() && vigenciaAtivaNaData(plano, ref)
			? avaliarSituacaoPrazo(plano.getProximoVencimento(), plano.getDiasAvisoPrevio(), ref)
			: SituacaoPrazoPapeleira.SEM_PROGRAMACAO;
		long dias = plano.getProximoVencimento() == null
			? 0L
			: ChronoUnit.DAYS.between(ref, plano.getProximoVencimento());
		return new PapeleiraPlanoResponse(
			plano.getId(),
			pap.getId(),
			pap.getCodigo(),
			setor.getId(),
			setor.getNome(),
			setor.getCodigo(),
			plano.getTipoServico(),
			plano.getRegraCiclo(),
			plano.getPeriodicidadeDias(),
			plano.getVigenciaInicio(),
			plano.getVigenciaFim(),
			plano.getDiasAvisoPrevio(),
			plano.getOrigemConfiguracao(),
			plano.getUltimaExecucaoValidaEm(),
			plano.getProximoVencimento(),
			situacao,
			dias,
			plano.getUltimoAvisoEnviadoEm(),
			plano.isAtivo()
		);
	}
}
