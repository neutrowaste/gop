package br.com.gop.services;

import br.com.gop.models.ChecklistItem;
import br.com.gop.models.ChecklistItemRequest;
import br.com.gop.models.ChecklistItemResponse;
import br.com.gop.models.ChecklistModelo;
import br.com.gop.models.ChecklistModeloRequest;
import br.com.gop.models.ChecklistModeloResponse;
import br.com.gop.models.ChecklistVersao;
import br.com.gop.models.ChecklistVersaoRequest;
import br.com.gop.models.ChecklistVersaoResponse;
import br.com.gop.models.Empresa;
import br.com.gop.models.ExigenciaEvidenciaChecklist;
import br.com.gop.models.StatusVersaoChecklist;
import br.com.gop.models.TipoRespostaChecklist;
import br.com.gop.models.TipoServicoPapeleira;
import br.com.gop.repositories.ChecklistModeloRepository;
import br.com.gop.repositories.ChecklistVersaoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Gestão de modelos e versões imutáveis de checklists de Papeleiras (PAP-001 WEB-08/09, QA-10).
 */
@Service
@Profile("postgres")
public class ChecklistPapeleiraService {

	private static final Logger LOGGER = LoggerFactory.getLogger(ChecklistPapeleiraService.class);

	private final EmpresaService empresaService;
	private final PapeleiraService papeleiraService;
	private final ChecklistModeloRepository modeloRepository;
	private final ChecklistVersaoRepository versaoRepository;
	private final AuditoriaService auditoriaService;

	public ChecklistPapeleiraService(
		EmpresaService empresaService,
		PapeleiraService papeleiraService,
		ChecklistModeloRepository modeloRepository,
		ChecklistVersaoRepository versaoRepository,
		AuditoriaService auditoriaService
	) {
		this.empresaService = empresaService;
		this.papeleiraService = papeleiraService;
		this.modeloRepository = modeloRepository;
		this.versaoRepository = versaoRepository;
		this.auditoriaService = auditoriaService;
	}

	@Transactional(readOnly = true)
	public List<ChecklistModeloResponse> listarModelos(Long empresaId) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		empresaService.buscarEntidade(empresaId);
		return modeloRepository.findByEmpresaIdOrderByNomeAsc(empresaId)
			.stream()
			.map(modelo -> paraModeloResponse(modelo, versaoRepository.findByEmpresaIdAndModeloIdComItens(empresaId, modelo.getId())))
			.toList();
	}

	@Transactional(readOnly = true)
	public ChecklistModeloResponse buscarModelo(Long empresaId, Long id) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		ChecklistModelo modelo = buscarModeloEntidade(empresaId, id);
		List<ChecklistVersao> versoes = versaoRepository.findByEmpresaIdAndModeloIdComItens(empresaId, id);
		return paraModeloResponse(modelo, versoes);
	}

	@Transactional
	public ChecklistModeloResponse criarModelo(Long empresaId, ChecklistModeloRequest request) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		String codigo = normalizarCodigo(request.codigo());
		if (modeloRepository.existsByEmpresaIdAndCodigoIgnoreCase(empresaId, codigo)) {
			throw new ConflitoNegocioException("Já existe modelo de checklist com este código na empresa");
		}

		ChecklistModelo modelo = new ChecklistModelo();
		modelo.setEmpresa(empresa);
		modelo.setCodigo(codigo);
		modelo.setNome(request.nome().strip());
		modelo.setDescricao(normalizarOpcional(request.descricao(), 400));
		modelo.setTipoServico(request.tipoServico());
		modelo.setCodigoContrato(normalizarOpcional(request.codigoContrato(), 80));
		modelo.setAtivo(request.ativo() == null || request.ativo());
		modeloRepository.save(modelo);

		ChecklistVersao versaoInicial = new ChecklistVersao();
		versaoInicial.setEmpresa(empresa);
		versaoInicial.setModelo(modelo);
		versaoInicial.setNumeroVersao(1);
		versaoInicial.setStatus(StatusVersaoChecklist.RASCUNHO);
		versaoInicial.setVigenciaInicio(LocalDate.now());
		if (Boolean.TRUE.equals(request.preencherItensPadrao())) {
			preencherItensIlustrativosPap001(empresa, versaoInicial);
		}
		versaoRepository.save(versaoInicial);

		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("codigo", codigo);
		payload.put("nome", modelo.getNome());
		payload.put("tipoServico", modelo.getTipoServico().name());
		payload.put("versaoInicialId", versaoInicial.getId());
		auditoriaService.registrar(empresa, "CHECKLIST_MODELO_CRIADO", "ChecklistModelo", modelo.getId(), payload);
		LOGGER.info("Modelo de checklist criado: id={}, empresaId={}, codigo={}", modelo.getId(), empresaId, codigo);
		return paraModeloResponse(modelo, List.of(versaoInicial));
	}

	@Transactional
	public ChecklistModeloResponse atualizarModelo(Long empresaId, Long id, ChecklistModeloRequest request) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		ChecklistModelo modelo = buscarModeloEntidade(empresaId, id);
		String codigo = normalizarCodigo(request.codigo());
		if (modeloRepository.existsByEmpresaIdAndCodigoIgnoreCaseAndIdNot(empresaId, codigo, id)) {
			throw new ConflitoNegocioException("Já existe modelo de checklist com este código na empresa");
		}

		modelo.setCodigo(codigo);
		modelo.setNome(request.nome().strip());
		modelo.setDescricao(normalizarOpcional(request.descricao(), 400));
		modelo.setTipoServico(request.tipoServico());
		modelo.setCodigoContrato(normalizarOpcional(request.codigoContrato(), 80));
		if (request.ativo() != null) {
			modelo.setAtivo(request.ativo());
		}
		modeloRepository.save(modelo);

		auditoriaService.registrar(
			empresa,
			"CHECKLIST_MODELO_ATUALIZADO",
			"ChecklistModelo",
			id,
			Map.of("codigo", codigo, "nome", modelo.getNome(), "ativo", modelo.isAtivo())
		);
		return buscarModelo(empresaId, id);
	}

	@Transactional
	public ChecklistVersaoResponse criarNovaVersao(Long empresaId, Long modeloId) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		ChecklistModelo modelo = buscarModeloEntidade(empresaId, modeloId);

		List<ChecklistVersao> existentes = versaoRepository.findByEmpresaIdAndModeloIdComItens(empresaId, modeloId);
		boolean temRascunho = existentes.stream().anyMatch(v -> v.getStatus() == StatusVersaoChecklist.RASCUNHO);
		if (temRascunho) {
			throw new RegraNegocioException("Já existe uma versão em rascunho para este modelo. Edite ou publique o rascunho atual.");
		}

		ChecklistVersao anterior = existentes.isEmpty() ? null : existentes.get(0);
		int proximoNumero = anterior == null ? 1 : anterior.getNumeroVersao() + 1;

		ChecklistVersao nova = new ChecklistVersao();
		nova.setEmpresa(empresa);
		nova.setModelo(modelo);
		nova.setNumeroVersao(proximoNumero);
		nova.setStatus(StatusVersaoChecklist.RASCUNHO);
		nova.setVigenciaInicio(LocalDate.now());
		if (anterior != null) {
			for (ChecklistItem origem : anterior.getItens()) {
				ChecklistItem copia = new ChecklistItem();
				copia.setEmpresa(empresa);
				copia.setVersao(nova);
				copia.setOrdem(origem.getOrdem());
				copia.setCodigo(origem.getCodigo());
				copia.setTitulo(origem.getTitulo());
				copia.setTipoResposta(origem.getTipoResposta());
				copia.setObrigatorio(origem.isObrigatorio());
				copia.setExigenciaEvidencia(origem.getExigenciaEvidencia());
				copia.setGeraManutencaoSeNaoConforme(origem.isGeraManutencaoSeNaoConforme());
				copia.setAjuda(origem.getAjuda());
				nova.getItens().add(copia);
			}
		}
		versaoRepository.save(nova);

		auditoriaService.registrar(
			empresa,
			"CHECKLIST_VERSAO_CRIADA",
			"ChecklistVersao",
			nova.getId(),
			Map.of("modeloId", modeloId, "numeroVersao", proximoNumero)
		);
		LOGGER.info("Nova versão de checklist criada: modeloId={}, versao=v{}", modeloId, proximoNumero);
		return paraVersaoResponse(nova);
	}

	@Transactional
	public ChecklistVersaoResponse atualizarVersaoRascunho(
		Long empresaId,
		Long modeloId,
		Long versaoId,
		ChecklistVersaoRequest request
	) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		ChecklistVersao versao = buscarVersaoEntidade(empresaId, modeloId, versaoId);
		if (versao.getStatus() != StatusVersaoChecklist.RASCUNHO) {
			throw new RegraNegocioException(
				"Versão já publicada ou arquivada é imutável (WEB-09). Crie uma nova versão para alterar itens."
			);
		}
		if (request.vigenciaInicio() != null && request.vigenciaFim() != null
			&& request.vigenciaFim().isBefore(request.vigenciaInicio())) {
			throw new RegraNegocioException("Data final de vigência não pode ser anterior ao início");
		}

		versao.setVigenciaInicio(request.vigenciaInicio());
		versao.setVigenciaFim(request.vigenciaFim());
		versao.setObservacoes(normalizarOpcional(request.observacoes(), 400));

		if (request.itens() != null) {
			Set<String> codigos = new HashSet<>();
			versao.getItens().clear();
			List<ChecklistItemRequest> ordenados = request.itens().stream()
				.sorted(Comparator.comparing(ChecklistItemRequest::ordem))
				.toList();
			int ordem = 1;
			for (ChecklistItemRequest itemReq : ordenados) {
				String codigoItem = normalizarCodigo(itemReq.codigo());
				if (!codigos.add(codigoItem)) {
					throw new RegraNegocioException("Código de item duplicado nesta versão: " + codigoItem);
				}
				ChecklistItem item = new ChecklistItem();
				item.setEmpresa(empresa);
				item.setVersao(versao);
				item.setOrdem(ordem++);
				item.setCodigo(codigoItem);
				item.setTitulo(itemReq.titulo().strip());
				item.setTipoResposta(itemReq.tipoResposta());
				item.setObrigatorio(itemReq.obrigatorio() == null || itemReq.obrigatorio());
				item.setExigenciaEvidencia(
					itemReq.exigenciaEvidencia() == null
						? ExigenciaEvidenciaChecklist.NENHUMA
						: itemReq.exigenciaEvidencia()
				);
				item.setGeraManutencaoSeNaoConforme(Boolean.TRUE.equals(itemReq.geraManutencaoSeNaoConforme()));
				item.setAjuda(normalizarOpcional(itemReq.ajuda(), 300));
				versao.getItens().add(item);
			}
		}

		versaoRepository.save(versao);
		auditoriaService.registrar(
			empresa,
			"CHECKLIST_VERSAO_ATUALIZADA",
			"ChecklistVersao",
			versao.getId(),
			Map.of("modeloId", modeloId, "numeroVersao", versao.getNumeroVersao(), "itens", versao.getItens().size())
		);
		return paraVersaoResponse(versao);
	}

	@Transactional
	public ChecklistVersaoResponse publicarVersao(Long empresaId, Long modeloId, Long versaoId, Long usuarioId) {
		papeleiraService.garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		ChecklistVersao versao = buscarVersaoEntidade(empresaId, modeloId, versaoId);
		if (versao.getStatus() != StatusVersaoChecklist.RASCUNHO) {
			throw new RegraNegocioException("Somente versões em rascunho podem ser publicadas");
		}
		if (versao.getItens().isEmpty()) {
			throw new RegraNegocioException("Adicione ao menos um item ao checklist antes de publicar");
		}

		for (ChecklistVersao antiga : versaoRepository.findByModeloIdAndStatus(modeloId, StatusVersaoChecklist.PUBLICADA)) {
			antiga.setStatus(StatusVersaoChecklist.ARQUIVADA);
			versaoRepository.save(antiga);
		}

		versao.setStatus(StatusVersaoChecklist.PUBLICADA);
		versao.setPublicadaEm(Instant.now());
		versao.setPublicadaPorUsuarioId(usuarioId);
		if (versao.getVigenciaInicio() == null) {
			versao.setVigenciaInicio(LocalDate.now());
		}
		versaoRepository.save(versao);

		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("modeloId", modeloId);
		payload.put("numeroVersao", versao.getNumeroVersao());
		payload.put("itens", versao.getItens().size());
		auditoriaService.registrar(empresa, "CHECKLIST_VERSAO_PUBLICADA", "ChecklistVersao", versao.getId(), payload);
		LOGGER.info("Checklist publicado: modeloId={}, versaoId={}, v{}", modeloId, versaoId, versao.getNumeroVersao());
		return paraVersaoResponse(versao);
	}

	private void preencherItensIlustrativosPap001(Empresa empresa, ChecklistVersao versao) {
		TipoServicoPapeleira tipo = versao.getModelo() == null ? null : versao.getModelo().getTipoServico();
		List<ChecklistItem> padrao;
		if (tipo == TipoServicoPapeleira.HIGIENIZACAO) {
			padrao = List.of(
				itemPadrao(empresa, versao, 1, "HIGIENIZACAO", "Higienização realizada",
					TipoRespostaChecklist.SIM_NAO_NA, true, ExigenciaEvidenciaChecklist.QUANDO_SIM, false,
					"Registrar foto de comprovação quando executada"),
				itemPadrao(empresa, versao, 2, "CONSERVACAO_LIMPEZA", "Papeleira limpa e livre de resíduos ao redor",
					TipoRespostaChecklist.CONFORME_NAO_CONFORME, true, ExigenciaEvidenciaChecklist.QUANDO_NAO_CONFORME, false,
					"Conferir limpeza externa, tampa/boca e entorno imediato")
			);
		} else if (tipo == TipoServicoPapeleira.VISTORIA) {
			padrao = List.of(
				itemPadrao(empresa, versao, 1, "ESTRUTURA", "Estrutura em boas condições",
					TipoRespostaChecklist.CONFORME_NAO_CONFORME, true, ExigenciaEvidenciaChecklist.QUANDO_NAO_CONFORME, true,
					"Fotografar caso haja quebra, trinca ou desgaste"),
				itemPadrao(empresa, versao, 2, "FIXACAO", "Fixação em boas condições",
					TipoRespostaChecklist.CONFORME_NAO_CONFORME, true, ExigenciaEvidenciaChecklist.QUANDO_NAO_CONFORME, true,
					"Verificar suporte/poste e parafusos"),
				itemPadrao(empresa, versao, 3, "IDENTIFICACAO", "Identificação legível",
					TipoRespostaChecklist.CONFORME_NAO_CONFORME, true, ExigenciaEvidenciaChecklist.QUANDO_NAO_CONFORME, false,
					"Conferir código visual na papeleira"),
				itemPadrao(empresa, versao, 4, "REPARO_TROCA", "Necessidade de reparo ou troca",
					TipoRespostaChecklist.REPARO_TROCA, true, ExigenciaEvidenciaChecklist.QUANDO_DANO, true,
					"Descrever e fotografar o problema físico quando aplicável")
			);
		} else if (tipo == TipoServicoPapeleira.MANUTENCAO_PREVENTIVA) {
			padrao = List.of(
				itemPadrao(empresa, versao, 1, "REVISAO_PREVENTIVA", "Revisão preventiva executada",
					TipoRespostaChecklist.SIM_NAO_NA, true, ExigenciaEvidenciaChecklist.QUANDO_SIM, false,
					"Registrar foto após a intervenção preventiva"),
				itemPadrao(empresa, versao, 2, "REAPERTO_FIXACAO", "Reaperto de fixação e suporte verificado",
					TipoRespostaChecklist.CONFORME_NAO_CONFORME, true, ExigenciaEvidenciaChecklist.QUANDO_NAO_CONFORME, true,
					"Avaliar necessidade de substituição de componentes"),
				itemPadrao(empresa, versao, 3, "REPARO_TROCA", "Necessidade de reparo corretivo ou troca",
					TipoRespostaChecklist.REPARO_TROCA, true, ExigenciaEvidenciaChecklist.QUANDO_DANO, true,
					"Abrir demanda corretiva caso persista dano estrutural")
			);
		} else {
			padrao = List.of(
				itemPadrao(empresa, versao, 1, "HIGIENIZACAO", "Higienização realizada",
					TipoRespostaChecklist.SIM_NAO_NA, true, ExigenciaEvidenciaChecklist.QUANDO_SIM, false,
					"Registrar foto de comprovação quando executada"),
				itemPadrao(empresa, versao, 2, "ESTRUTURA", "Estrutura em boas condições",
					TipoRespostaChecklist.CONFORME_NAO_CONFORME, true, ExigenciaEvidenciaChecklist.QUANDO_NAO_CONFORME, true,
					"Fotografar caso haja quebra, trinca ou desgaste"),
				itemPadrao(empresa, versao, 3, "FIXACAO", "Fixação em boas condições",
					TipoRespostaChecklist.CONFORME_NAO_CONFORME, true, ExigenciaEvidenciaChecklist.QUANDO_NAO_CONFORME, true,
					"Verificar suporte/poste e parafusos"),
				itemPadrao(empresa, versao, 4, "IDENTIFICACAO", "Identificação legível",
					TipoRespostaChecklist.CONFORME_NAO_CONFORME, true, ExigenciaEvidenciaChecklist.QUANDO_NAO_CONFORME, false,
					"Conferir código visual na papeleira"),
				itemPadrao(empresa, versao, 5, "REPARO_TROCA", "Necessidade de reparo ou troca",
					TipoRespostaChecklist.REPARO_TROCA, true, ExigenciaEvidenciaChecklist.QUANDO_DANO, true,
					"Descrever e fotografar o problema físico quando aplicável")
			);
		}
		versao.getItens().addAll(padrao);
	}

	private static ChecklistItem itemPadrao(
		Empresa empresa,
		ChecklistVersao versao,
		int ordem,
		String codigo,
		String titulo,
		TipoRespostaChecklist tipo,
		boolean obrigatorio,
		ExigenciaEvidenciaChecklist evidencia,
		boolean geraManutencao,
		String ajuda
	) {
		ChecklistItem item = new ChecklistItem();
		item.setEmpresa(empresa);
		item.setVersao(versao);
		item.setOrdem(ordem);
		item.setCodigo(codigo);
		item.setTitulo(titulo);
		item.setTipoResposta(tipo);
		item.setObrigatorio(obrigatorio);
		item.setExigenciaEvidencia(evidencia);
		item.setGeraManutencaoSeNaoConforme(geraManutencao);
		item.setAjuda(ajuda);
		return item;
	}

	private ChecklistModelo buscarModeloEntidade(Long empresaId, Long id) {
		return modeloRepository.findByIdAndEmpresaId(id, empresaId)
			.orElseThrow(() -> new RecursoNaoEncontradoException("Modelo de checklist não encontrado"));
	}

	private ChecklistVersao buscarVersaoEntidade(Long empresaId, Long modeloId, Long versaoId) {
		ChecklistVersao versao = versaoRepository.findByIdAndEmpresaIdComItens(versaoId, empresaId)
			.orElseThrow(() -> new RecursoNaoEncontradoException("Versão de checklist não encontrada"));
		if (!versao.getModelo().getId().equals(modeloId)) {
			throw new RecursoNaoEncontradoException("Versão não pertence ao modelo informado");
		}
		return versao;
	}

	private Empresa empresaAtiva(Long empresaId) {
		Empresa empresa = empresaService.buscarEntidade(empresaId);
		if (!empresa.isAtivo()) {
			throw new RegraNegocioException("Empresa inativa");
		}
		return empresa;
	}

	private static String normalizarCodigo(String valor) {
		if (valor == null || valor.isBlank()) {
			throw new RegraNegocioException("Código é obrigatório");
		}
		String limpo = valor.strip().toUpperCase(Locale.ROOT);
		return limpo.length() > 60 ? limpo.substring(0, 60) : limpo;
	}

	private static String normalizarOpcional(String valor, int maxLen) {
		if (valor == null || valor.isBlank()) {
			return null;
		}
		String limpo = valor.strip();
		return limpo.length() > maxLen ? limpo.substring(0, maxLen) : limpo;
	}

	private ChecklistModeloResponse paraModeloResponse(ChecklistModelo modelo, List<ChecklistVersao> versoes) {
		ChecklistVersao publicada = versoes.stream()
			.filter(v -> v.getStatus() == StatusVersaoChecklist.PUBLICADA)
			.findFirst()
			.orElse(null);
		return new ChecklistModeloResponse(
			modelo.getId(),
			modelo.getCodigo(),
			modelo.getNome(),
			modelo.getDescricao(),
			modelo.getTipoServico(),
			modelo.getCodigoContrato(),
			modelo.isAtivo(),
			publicada == null ? null : publicada.getNumeroVersao(),
			publicada == null ? null : publicada.getId(),
			versoes.stream().map(this::paraVersaoResponse).toList()
		);
	}

	private ChecklistVersaoResponse paraVersaoResponse(ChecklistVersao versao) {
		List<ChecklistItemResponse> itens = versao.getItens().stream()
			.sorted(Comparator.comparing(ChecklistItem::getOrdem))
			.map(item -> new ChecklistItemResponse(
				item.getId(),
				item.getOrdem(),
				item.getCodigo(),
				item.getTitulo(),
				item.getTipoResposta(),
				item.isObrigatorio(),
				item.getExigenciaEvidencia(),
				item.isGeraManutencaoSeNaoConforme(),
				item.getAjuda()
			))
			.toList();
		return new ChecklistVersaoResponse(
			versao.getId(),
			versao.getModelo().getId(),
			versao.getNumeroVersao(),
			versao.getStatus(),
			versao.getVigenciaInicio(),
			versao.getVigenciaFim(),
			versao.getPublicadaEm(),
			versao.getPublicadaPorUsuarioId(),
			versao.getObservacoes(),
			itens
		);
	}
}
