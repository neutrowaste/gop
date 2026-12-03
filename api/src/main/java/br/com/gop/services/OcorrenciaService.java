package br.com.gop.services;

import br.com.gop.models.Empresa;
import br.com.gop.models.Equipamento;
import br.com.gop.models.Escala;
import br.com.gop.models.LocalOcorrenciaResponse;
import br.com.gop.models.Ocorrencia;
import br.com.gop.models.OcorrenciaResolucaoRequest;
import br.com.gop.models.OcorrenciaResponse;
import br.com.gop.models.StatusOcorrencia;
import br.com.gop.models.TipoOcorrencia;
import br.com.gop.models.TrechoExecucao;
import br.com.gop.models.Usuario;
import br.com.gop.repositories.OcorrenciaRepository;
import br.com.gop.repositories.UsuarioRepository;
import br.com.gop.security.SegurancaContexto;
import br.com.gop.security.UsuarioTokenPrincipal;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Ocorrências automáticas do motor de Varrição (RN-001): ordem do plano
 * pulada e GPS em silêncio. Resolução/justificativa fica auditada
 * (mesmo padrão de AuditoriaService dos demais módulos).
 */
@Service
@Profile("postgres")
public class OcorrenciaService {

	private static final Logger LOGGER = LoggerFactory.getLogger(OcorrenciaService.class);

	private static final Sort ORDENACAO_PADRAO = Sort.by(Sort.Order.desc("detectadaEm"));

	private final EmpresaService empresaService;
	private final UsuarioRepository usuarioRepository;
	private final OcorrenciaRepository ocorrenciaRepository;
	private final AuditoriaService auditoriaService;
	private final MapaOperacionalService mapaOperacionalService;
	private final EvidenciaArquivoService evidenciaArquivoService;

	public OcorrenciaService(
		EmpresaService empresaService,
		UsuarioRepository usuarioRepository,
		OcorrenciaRepository ocorrenciaRepository,
		AuditoriaService auditoriaService,
		MapaOperacionalService mapaOperacionalService,
		EvidenciaArquivoService evidenciaArquivoService
	) {
		this.empresaService = empresaService;
		this.usuarioRepository = usuarioRepository;
		this.ocorrenciaRepository = ocorrenciaRepository;
		this.auditoriaService = auditoriaService;
		this.mapaOperacionalService = mapaOperacionalService;
		this.evidenciaArquivoService = evidenciaArquivoService;
	}

	/**
	 * Admin da empresa e quem gerencia usuários enxergam a operação inteira
	 * (painel web). No app, o supervisor comum só recebe as escalas em que
	 * ele está designado no dia.
	 */
	static boolean restringeAoProprioSupervisor(UsuarioTokenPrincipal principal) {
		boolean admin = principal.papeis() != null && principal.papeis().stream()
			.anyMatch(papel -> "ADMIN_EMPRESA".equalsIgnoreCase(papel));
		boolean gerenciaUsuarios = principal.permissoes() != null && principal.permissoes().stream()
			.anyMatch(permissao -> "EMPRESA_USUARIO_GERENCIAR".equalsIgnoreCase(permissao));
		return !admin && !gerenciaUsuarios;
	}

	@Transactional(readOnly = true)
	public List<OcorrenciaResponse> listar(
		Long empresaId,
		LocalDate data,
		Long setorId,
		StatusOcorrencia status,
		TipoOcorrencia tipo
	) {
		empresaService.buscarEntidade(empresaId);
		UsuarioTokenPrincipal principal = SegurancaContexto.principalAtual();
		Long supervisorId = restringeAoProprioSupervisor(principal) ? principal.usuarioId() : null;
		Specification<Ocorrencia> filtro = comFiltros(empresaId, data, setorId, status, tipo, supervisorId);
		return ocorrenciaRepository.findAll(filtro, ORDENACAO_PADRAO)
			.stream()
			.map(this::paraResponse)
			.toList();
	}

	private Specification<Ocorrencia> comFiltros(
		Long empresaId,
		LocalDate data,
		Long setorId,
		StatusOcorrencia status,
		TipoOcorrencia tipo,
		Long supervisorId
	) {
		return (root, query, cb) -> {
			List<Predicate> predicados = new ArrayList<>();
			predicados.add(cb.equal(root.get("empresa").get("id"), empresaId));
			Join<Object, Object> escala = root.join("escala");
			if (supervisorId != null) {
				predicados.add(cb.equal(escala.get("supervisor").get("id"), supervisorId));
			}
			if (data != null) {
				predicados.add(cb.equal(escala.get("data"), data));
			}
			if (setorId != null) {
				predicados.add(cb.equal(escala.get("setor").get("id"), setorId));
			}
			if (status != null) {
				predicados.add(cb.equal(root.get("status"), status));
			}
			if (tipo != null) {
				predicados.add(cb.equal(root.get("tipo"), tipo));
			}
			return cb.and(predicados.toArray(new Predicate[0]));
		};
	}

	@Transactional(readOnly = true)
	public OcorrenciaResponse buscar(Long empresaId, Long id) {
		return paraResponse(buscarEntidade(empresaId, id));
	}

	@Transactional(readOnly = true)
	public LocalOcorrenciaResponse local(Long empresaId, Long id) {
		Ocorrencia ocorrencia = buscarEntidade(empresaId, id);
		Escala escala = ocorrencia.getEscala();
		TrechoExecucao trechoExecucao = ocorrencia.getTrechoExecucao();
		return new LocalOcorrenciaResponse(
			trechoExecucao != null ? trechoExecucao.getId() : null,
			mapaOperacionalService.ativoDaOcorrencia(empresaId, escala, ocorrencia.getEquipamento()),
			mapaOperacionalService.trechosDaEscala(escala)
		);
	}

	@Transactional
	public OcorrenciaResponse resolver(Long empresaId, Long id, OcorrenciaResolucaoRequest request) {
		return resolver(empresaId, id, request, null);
	}

	@Transactional
	public OcorrenciaResponse resolver(
		Long empresaId,
		Long id,
		OcorrenciaResolucaoRequest request,
		MultipartFile foto
	) {
		if (request.status() != StatusOcorrencia.RESOLVIDA && request.status() != StatusOcorrencia.JUSTIFICADA) {
			throw new RegraNegocioException("Status de resolução deve ser RESOLVIDA ou JUSTIFICADA");
		}
		Empresa empresa = empresaService.buscarEntidade(empresaId);
		Ocorrencia ocorrencia = buscarEntidade(empresaId, id);
		if (ocorrencia.getStatus() != StatusOcorrencia.ABERTA) {
			throw new RegraNegocioException("Ocorrência já foi tratada");
		}
		String observacao = observacaoNormalizada(request.observacao());
		byte[] bytesFoto = lerFoto(foto);
		String caminhoFoto = null;
		try {
			if (bytesFoto != null) {
				EvidenciaArquivoService.Gravacao gravacao = evidenciaArquivoService.gravar(empresaId, id, bytesFoto);
				caminhoFoto = gravacao.caminhoRelativo();
				ocorrencia.setEvidenciaArquivo(gravacao.caminhoRelativo());
				ocorrencia.setEvidenciaContentType(gravacao.contentType());
			}
			ocorrencia.setStatus(request.status());
			ocorrencia.setResolvidaEm(Instant.now());
			ocorrencia.setObservacaoResolucao(observacao);
			Long usuarioId = SegurancaContexto.usuarioIdAtual();
			if (usuarioId != null) {
				ocorrencia.setResolvidaPorUsuario(usuarioRepository.getReferenceById(usuarioId));
			}
			ocorrenciaRepository.save(ocorrencia);
			auditoriaService.registrar(
				empresa,
				request.status() == StatusOcorrencia.JUSTIFICADA ? "OCORRENCIA_JUSTIFICADA" : "OCORRENCIA_RESOLVIDA",
				"Ocorrencia",
				id,
				Map.of(
					"tipo", ocorrencia.getTipo().name(),
					"status", ocorrencia.getStatus().name(),
					"foto", String.valueOf(bytesFoto != null)
				)
			);
		} catch (RuntimeException exception) {
			evidenciaArquivoService.apagar(caminhoFoto);
			throw exception;
		}

		LOGGER.info("Ocorrência {}: id={}, empresaId={}, foto={}", ocorrencia.getStatus(), id, empresaId, bytesFoto != null);
		return paraResponse(ocorrencia);
	}

	@Transactional(readOnly = true)
	public EvidenciaConteudo evidencia(Long empresaId, Long id) {
		Ocorrencia ocorrencia = buscarEntidade(empresaId, id);
		String caminho = ocorrencia.getEvidenciaArquivo();
		if (caminho == null || caminho.isBlank()) {
			throw new RecursoNaoEncontradoException("Evidência não encontrada");
		}
		String tipo = ocorrencia.getEvidenciaContentType() == null
			? "application/octet-stream"
			: ocorrencia.getEvidenciaContentType();
		return new EvidenciaConteudo(tipo, evidenciaArquivoService.abrir(caminho));
	}

	private byte[] lerFoto(MultipartFile foto) {
		if (foto == null || foto.isEmpty()) {
			return null;
		}
		try {
			return foto.getBytes();
		} catch (java.io.IOException exception) {
			throw new RegraNegocioException("Não foi possível ler a foto");
		}
	}

	private String observacaoNormalizada(String observacao) {
		if (observacao == null) {
			return null;
		}
		String texto = observacao.trim();
		if (texto.isEmpty()) {
			return null;
		}
		if (texto.length() > 500) {
			throw new RegraNegocioException("Observação deve ter no máximo 500 caracteres");
		}
		return texto;
	}

	@Transactional(readOnly = true)
	public Ocorrencia buscarEntidade(Long empresaId, Long id) {
		Ocorrencia ocorrencia = ocorrenciaRepository.findByIdAndEmpresaId(id, empresaId)
			.orElseThrow(() -> new RecursoNaoEncontradoException("Ocorrência não encontrada"));
		UsuarioTokenPrincipal principal = SegurancaContexto.principalAtual();
		if (restringeAoProprioSupervisor(principal)) {
			Long supervisorId = ocorrencia.getEscala().getSupervisor().getId();
			if (supervisorId == null || !supervisorId.equals(principal.usuarioId())) {
				throw new RecursoNaoEncontradoException("Ocorrência não encontrada");
			}
		}
		return ocorrencia;
	}

	/**
	 * Chamado pelo motor de cobertura ao detectar que um trecho foi concluído
	 * fora da sequência planejada. Idempotente: não duplica ocorrência aberta
	 * para o mesmo trecho do plano.
	 */
	@Transactional
	public void criarOrdemViolada(Empresa empresa, Escala escala, Equipamento equipamento, TrechoExecucao trechoExecucao) {
		boolean jaExiste = ocorrenciaRepository.existsByTrechoExecucaoIdAndTipoAndStatus(
			trechoExecucao.getId(),
			TipoOcorrencia.ORDEM_PLANO_VIOLADA,
			StatusOcorrencia.ABERTA
		);
		if (jaExiste) {
			return;
		}
		Ocorrencia ocorrencia = new Ocorrencia();
		ocorrencia.setEmpresa(empresa);
		ocorrencia.setEscala(escala);
		ocorrencia.setEquipamento(equipamento);
		ocorrencia.setTrechoExecucao(trechoExecucao);
		ocorrencia.setTipo(TipoOcorrencia.ORDEM_PLANO_VIOLADA);
		ocorrencia.setDescricao(
			"Trecho " + trechoExecucao.getTrecho().getCodigo()
				+ " (ordem " + trechoExecucao.getOrdem() + ") foi executado fora da sequência planejada do dia"
		);
		ocorrencia.setDetectadaEm(Instant.now());
		ocorrenciaRepository.save(ocorrencia);

		auditoriaService.registrar(
			empresa,
			"OCORRENCIA_ORDEM_VIOLADA_CRIADA",
			"Ocorrencia",
			ocorrencia.getId(),
			Map.of("escalaId", escala.getId(), "trechoExecucaoId", trechoExecucao.getId())
		);
		LOGGER.info(
			"Ocorrência ORDEM_PLANO_VIOLADA criada: escalaId={}, trechoExecucaoId={}",
			escala.getId(),
			trechoExecucao.getId()
		);
	}

	/**
	 * Resolve automaticamente ocorrências abertas de ORDEM_PLANO_VIOLADA cuja
	 * sequência foi regularizada (todos os trechos anteriores foram concluídos,
	 * ou seja, {@code primeiraOrdemPendente == null} ou
	 * {@code trechoExecucao.ordem < primeiraOrdemPendente}).
	 */
	@Transactional
	public void resolverAutomaticamenteOrdemViolada(Long escalaId, Integer primeiraOrdemPendente) {
		List<Ocorrencia> abertas = ocorrenciaRepository.findByEscalaIdAndTipoAndStatus(
			escalaId,
			TipoOcorrencia.ORDEM_PLANO_VIOLADA,
			StatusOcorrencia.ABERTA
		);
		Instant agora = Instant.now();
		for (Ocorrencia ocorrencia : abertas) {
			TrechoExecucao trechoExecucao = ocorrencia.getTrechoExecucao();
			if (trechoExecucao == null) {
				continue;
			}
			boolean regularizada = primeiraOrdemPendente == null
				|| trechoExecucao.getOrdem() < primeiraOrdemPendente;
			if (!regularizada) {
				continue;
			}
			ocorrencia.setStatus(StatusOcorrencia.RESOLVIDA);
			ocorrencia.setResolvidaEm(agora);
			ocorrencia.setObservacaoResolucao("Ordem do plano regularizada automaticamente");
			ocorrenciaRepository.save(ocorrencia);
			auditoriaService.registrar(
				ocorrencia.getEmpresa(),
				"OCORRENCIA_ORDEM_VIOLADA_RESOLVIDA_AUTO",
				"Ocorrencia",
				ocorrencia.getId(),
				Map.of("escalaId", escalaId, "trechoExecucaoId", trechoExecucao.getId())
			);
			LOGGER.info(
				"Ocorrência ORDEM_PLANO_VIOLADA resolvida automaticamente: id={}, escalaId={}, trechoExecucaoId={}",
				ocorrencia.getId(),
				escalaId,
				trechoExecucao.getId()
			);
		}
	}

	/**
	 * Chamado pelo SaudeGpsScheduler ao detectar silêncio de transmissão além
	 * do limiar configurado. Idempotente por (escala, equipamento).
	 */
	@Transactional
	public void criarGpsSilencioso(Empresa empresa, Escala escala, Equipamento equipamento, long minutosSemSinal) {
		boolean jaExiste = ocorrenciaRepository.existsByEscalaIdAndEquipamentoIdAndTipoAndStatus(
			escala.getId(),
			equipamento.getId(),
			TipoOcorrencia.GPS_SILENCIOSO,
			StatusOcorrencia.ABERTA
		);
		if (jaExiste) {
			return;
		}
		Ocorrencia ocorrencia = new Ocorrencia();
		ocorrencia.setEmpresa(empresa);
		ocorrencia.setEscala(escala);
		ocorrencia.setEquipamento(equipamento);
		ocorrencia.setTipo(TipoOcorrencia.GPS_SILENCIOSO);
		ocorrencia.setDescricao(
			"Ativo GPS " + equipamento.getCodigo() + " sem transmissão há " + minutosSemSinal + " minutos"
		);
		ocorrencia.setDetectadaEm(Instant.now());
		ocorrenciaRepository.save(ocorrencia);

		auditoriaService.registrar(
			empresa,
			"OCORRENCIA_GPS_SILENCIOSO_CRIADA",
			"Ocorrencia",
			ocorrencia.getId(),
			Map.of("escalaId", escala.getId(), "equipamentoId", equipamento.getId(), "minutos", minutosSemSinal)
		);
		LOGGER.info(
			"Ocorrência GPS_SILENCIOSO criada: escalaId={}, equipamentoId={}, minutos={}",
			escala.getId(),
			equipamento.getId(),
			minutosSemSinal
		);
	}

	/** Resolve automaticamente a ocorrência de GPS em silêncio quando o sinal é restabelecido. */
	@Transactional
	public void resolverAutomaticamenteGpsSilencioso(Long escalaId, Long equipamentoId) {
		ocorrenciaRepository.findByEscalaIdAndEquipamentoIdAndTipoAndStatus(
			escalaId,
			equipamentoId,
			TipoOcorrencia.GPS_SILENCIOSO,
			StatusOcorrencia.ABERTA
		).ifPresent(ocorrencia -> {
			ocorrencia.setStatus(StatusOcorrencia.RESOLVIDA);
			ocorrencia.setResolvidaEm(Instant.now());
			ocorrencia.setObservacaoResolucao("Sinal do GPS restabelecido automaticamente");
			ocorrenciaRepository.save(ocorrencia);
			LOGGER.info(
				"Ocorrência GPS_SILENCIOSO resolvida automaticamente: escalaId={}, equipamentoId={}",
				escalaId,
				equipamentoId
			);
		});
	}

	private OcorrenciaResponse paraResponse(Ocorrencia ocorrencia) {
		Escala escala = ocorrencia.getEscala();
		TrechoExecucao trechoExecucao = ocorrencia.getTrechoExecucao();
		return new OcorrenciaResponse(
			ocorrencia.getId(),
			escala.getId(),
			escala.getData(),
			escala.getSetor().getNome(),
			escala.nomesColaboradores(),
			ocorrencia.getEquipamento().getId(),
			ocorrencia.getEquipamento().getCodigo(),
			trechoExecucao != null ? trechoExecucao.getId() : null,
			trechoExecucao != null ? trechoExecucao.getTrecho().getCodigo() : null,
			ocorrencia.getTipo(),
			ocorrencia.getDescricao(),
			ocorrencia.getStatus(),
			ocorrencia.getDetectadaEm(),
			ocorrencia.getResolvidaEm(),
			ocorrencia.getResolvidaPorUsuario() != null ? ocorrencia.getResolvidaPorUsuario().getNome() : null,
			ocorrencia.getObservacaoResolucao(),
			ocorrencia.getEvidenciaArquivo() != null && !ocorrencia.getEvidenciaArquivo().isBlank(),
			ocorrencia.isAtivo()
		);
	}
}
