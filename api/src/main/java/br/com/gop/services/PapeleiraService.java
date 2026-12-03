package br.com.gop.services;

import br.com.gop.models.AuditoriaLog;
import br.com.gop.models.CondicaoFisicaPapeleira;
import br.com.gop.models.Empresa;
import br.com.gop.models.Papeleira;
import br.com.gop.models.PapeleiraAuditoriaResponse;
import br.com.gop.models.PapeleiraImportacaoConfirmarRequest;
import br.com.gop.models.PapeleiraImportacaoItemPreviewResponse;
import br.com.gop.models.PapeleiraImportacaoPreviewResponse;
import br.com.gop.models.PapeleiraImportacaoResultadoResponse;
import br.com.gop.models.PapeleiraPaginaResponse;
import br.com.gop.models.PapeleiraRequest;
import br.com.gop.models.PapeleiraResponse;
import br.com.gop.models.Setor;
import br.com.gop.repositories.AuditoriaLogRepository;
import br.com.gop.repositories.EmpresaModuloRepository;
import br.com.gop.repositories.PapeleiraRepository;
import jakarta.persistence.criteria.Predicate;
import org.locationtech.jts.geom.Point;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Cadastro base e geográfico do módulo de Papeleiras (PAP-001 WEB-01 a WEB-05).
 */
@Service
@Profile("postgres")
public class PapeleiraService {

	public static final String CODIGO_MODULO = "COLETA_PAPELEIRAS";
	private static final String ENTIDADE_AUDITORIA = "Papeleira";
	private static final int TAMANHO_PAGINA_PADRAO = 50;
	private static final int TAMANHO_PAGINA_MAXIMO = 200;
	private static final Logger LOGGER = LoggerFactory.getLogger(PapeleiraService.class);

	private final EmpresaService empresaService;
	private final SetorService setorService;
	private final EmpresaModuloRepository empresaModuloRepository;
	private final PapeleiraRepository papeleiraRepository;
	private final AuditoriaService auditoriaService;
	private final AuditoriaLogRepository auditoriaLogRepository;

	public PapeleiraService(
		EmpresaService empresaService,
		SetorService setorService,
		EmpresaModuloRepository empresaModuloRepository,
		PapeleiraRepository papeleiraRepository,
		AuditoriaService auditoriaService,
		AuditoriaLogRepository auditoriaLogRepository
	) {
		this.empresaService = empresaService;
		this.setorService = setorService;
		this.empresaModuloRepository = empresaModuloRepository;
		this.papeleiraRepository = papeleiraRepository;
		this.auditoriaService = auditoriaService;
		this.auditoriaLogRepository = auditoriaLogRepository;
	}

	@Transactional(readOnly = true)
	public PapeleiraPaginaResponse listar(
		Long empresaId,
		String busca,
		String codigo,
		String qrCode,
		Long setorId,
		Boolean ativo,
		String codigoContrato,
		Integer pagina,
		Integer tamanho
	) {
		garantirModuloHabilitado(empresaId);
		empresaService.buscarEntidade(empresaId);
		int page = pagina == null || pagina < 0 ? 0 : pagina;
		int size = tamanho == null || tamanho <= 0
			? TAMANHO_PAGINA_PADRAO
			: Math.min(tamanho, TAMANHO_PAGINA_MAXIMO);

		Specification<Papeleira> spec = comFiltros(empresaId, busca, codigo, qrCode, setorId, ativo, codigoContrato);
		PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Order.asc("codigo"), Sort.Order.asc("id")));
		Page<Papeleira> resultado = papeleiraRepository.findAll(spec, pageable);
		return new PapeleiraPaginaResponse(
			resultado.getContent().stream().map(this::paraResponse).toList(),
			resultado.getNumber(),
			resultado.getSize(),
			resultado.getTotalElements(),
			resultado.getTotalPages()
		);
	}

	@Transactional(readOnly = true)
	public PapeleiraResponse buscar(Long empresaId, Long id) {
		garantirModuloHabilitado(empresaId);
		return paraResponse(buscarEntidade(empresaId, id));
	}

	@Transactional(readOnly = true)
	public List<PapeleiraAuditoriaResponse> listarAuditoria(Long empresaId, Long id) {
		garantirModuloHabilitado(empresaId);
		buscarEntidade(empresaId, id);
		return auditoriaLogRepository.findHistorico(empresaId, ENTIDADE_AUDITORIA, id)
			.stream()
			.map(this::paraAuditoriaResponse)
			.toList();
	}

	@Transactional
	public PapeleiraResponse criar(Long empresaId, PapeleiraRequest request) {
		garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		Setor setor = buscarSetorPapeleiras(empresaId, request.setorId(), true);
		String codigo = normalizarObrigatorioUpper(request.codigo(), "Código da papeleira é obrigatório", 80);
		String qrCode = normalizarOpcional(request.qrCode(), 160);
		Point ponto = resolverPonto(request);

		garantirCodigoUnico(empresaId, codigo, null);
		if (qrCode != null) {
			garantirQrUnico(empresaId, qrCode, null);
		}

		Papeleira papeleira = new Papeleira();
		papeleira.setEmpresa(empresa);
		papeleira.setSetor(setor);
		papeleira.setCodigo(codigo);
		papeleira.setQrCode(qrCode);
		papeleira.setGeom(ponto);
		aplicarAtributosDescritivos(papeleira, request);
		papeleira.setCondicaoFisica(CondicaoFisicaPapeleira.NAO_AVALIADA);
		boolean ativa = request.ativo() == null || request.ativo();
		papeleira.setAtivo(ativa);
		if (!ativa) {
			papeleira.setMotivoInativacao(normalizarOpcional(request.motivoInativacao(), 300));
			papeleira.setInativadaEm(Instant.now());
		}
		papeleiraRepository.save(papeleira);

		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("codigo", codigo);
		payload.put("qrCode", qrCode);
		payload.put("setorId", setor.getId());
		payload.put("latitude", ponto.getY());
		payload.put("longitude", ponto.getX());
		payload.put("foraDoSetor", pontoForaDoSetor(setor, ponto));
		auditoriaService.registrar(empresa, "PAPELEIRA_CRIADA", ENTIDADE_AUDITORIA, papeleira.getId(), payload);
		LOGGER.info("Papeleira criada: id={}, empresaId={}, codigo={}, setorId={}", papeleira.getId(), empresaId, codigo, setor.getId());
		return paraResponse(papeleira);
	}

	@Transactional
	public PapeleiraResponse atualizar(Long empresaId, Long id, PapeleiraRequest request) {
		garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		Papeleira papeleira = buscarEntidade(empresaId, id);

		String codigoAnterior = papeleira.getCodigo();
		String qrAnterior = papeleira.getQrCode();
		Long setorAnteriorId = papeleira.getSetor().getId();
		double latAnterior = papeleira.getGeom().getY();
		double lngAnterior = papeleira.getGeom().getX();
		boolean ativoAnterior = papeleira.isAtivo();

		boolean mudouSetor = !setorAnteriorId.equals(request.setorId());
		Setor setor = buscarSetorPapeleiras(empresaId, request.setorId(), mudouSetor);
		String codigo = normalizarObrigatorioUpper(request.codigo(), "Código da papeleira é obrigatório", 80);
		String qrCode = normalizarOpcional(request.qrCode(), 160);
		Point ponto = resolverPonto(request);

		garantirCodigoUnico(empresaId, codigo, id);
		if (qrCode != null) {
			garantirQrUnico(empresaId, qrCode, id);
		}

		papeleira.setSetor(setor);
		papeleira.setCodigo(codigo);
		papeleira.setQrCode(qrCode);
		papeleira.setGeom(ponto);
		aplicarAtributosDescritivos(papeleira, request);
		if (request.ativo() != null) {
			papeleira.setAtivo(request.ativo());
			if (!request.ativo()) {
				papeleira.setMotivoInativacao(normalizarOpcional(request.motivoInativacao(), 300));
				if (ativoAnterior) {
					papeleira.setInativadaEm(Instant.now());
				}
			} else if (!ativoAnterior) {
				papeleira.setMotivoInativacao(null);
				papeleira.setInativadaEm(null);
			}
		}
		papeleiraRepository.save(papeleira);

		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("codigoAnterior", codigoAnterior);
		payload.put("codigo", codigo);
		payload.put("qrCodeAnterior", qrAnterior);
		payload.put("qrCode", qrCode);
		payload.put("setorIdAnterior", setorAnteriorId);
		payload.put("setorId", setor.getId());
		payload.put("latitudeAnterior", latAnterior);
		payload.put("longitudeAnterior", lngAnterior);
		payload.put("latitude", ponto.getY());
		payload.put("longitude", ponto.getX());
		payload.put("ativoAnterior", ativoAnterior);
		payload.put("ativo", papeleira.isAtivo());
		if (papeleira.getMotivoInativacao() != null) {
			payload.put("motivoInativacao", papeleira.getMotivoInativacao());
		}
		auditoriaService.registrar(empresa, "PAPELEIRA_ATUALIZADA", ENTIDADE_AUDITORIA, id, payload);
		LOGGER.info("Papeleira atualizada: id={}, empresaId={}, codigo={}", id, empresaId, codigo);
		return paraResponse(papeleira);
	}

	@Transactional
	public PapeleiraResponse inativar(Long empresaId, Long id, String motivo) {
		garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		Papeleira papeleira = buscarEntidade(empresaId, id);
		String motivoNormalizado = normalizarOpcional(motivo, 300);

		papeleira.setAtivo(false);
		papeleira.setMotivoInativacao(motivoNormalizado);
		if (papeleira.getInativadaEm() == null) {
			papeleira.setInativadaEm(Instant.now());
		}
		papeleiraRepository.save(papeleira);

		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("codigo", papeleira.getCodigo());
		payload.put("qrCode", papeleira.getQrCode());
		payload.put("motivo", motivoNormalizado);
		auditoriaService.registrar(empresa, "PAPELEIRA_INATIVADA", ENTIDADE_AUDITORIA, id, payload);
		LOGGER.info("Papeleira inativada: id={}, empresaId={}, codigo={}", id, empresaId, papeleira.getCodigo());
		return paraResponse(papeleira);
	}

	@Transactional(readOnly = true)
	public PapeleiraImportacaoPreviewResponse preVisualizarImportacao(
		Long empresaId,
		Long setorId,
		MultipartFile arquivo,
		ShapefilePapeleiraFeature.MapeamentoAtributos mapeamento,
		String charset
	) {
		garantirModuloHabilitado(empresaId);
		empresaAtiva(empresaId);
		Setor setor = buscarSetorPapeleiras(empresaId, setorId, true);
		ShapefilePapeleiraFeature.Leitura leitura = lerShapefileZip(arquivo, mapeamento, charset);

		List<Papeleira> existentes = papeleiraRepository.findByEmpresaIdOrderByCodigoAsc(empresaId);
		Map<String, Papeleira> porCodigo = new HashMap<>();
		Map<String, Papeleira> porQr = new HashMap<>();
		for (Papeleira p : existentes) {
			porCodigo.put(p.getCodigo().toUpperCase(Locale.ROOT), p);
			if (p.getQrCode() != null && !p.getQrCode().isBlank()) {
				porQr.put(p.getQrCode().toUpperCase(Locale.ROOT), p);
			}
		}

		Set<String> codigosLote = new HashSet<>();
		Set<String> qrsLote = new HashSet<>();
		List<PapeleiraImportacaoItemPreviewResponse> itens = new ArrayList<>();
		int validos = 0;
		int atualizaveis = 0;
		int duplicados = 0;
		int invalidos = 0;
		int foraDoSetorCount = 0;

		for (ShapefilePapeleiraFeature feature : leitura.features()) {
			String codigo = normalizarCodigoFeature(feature.codigo());
			String qr = normalizarOpcional(feature.qrCode(), 160);
			String qrChave = qr == null ? null : qr.toUpperCase(Locale.ROOT);
			Point ponto = feature.geom();
			Double lat = ponto == null ? null : ponto.getY();
			Double lng = ponto == null ? null : ponto.getX();
			String wkt = ponto == null ? null : GeometriaWkt.paraWkt(ponto);
			boolean fora = ponto != null && pontoForaDoSetor(setor, ponto);
			List<String> alertas = new ArrayList<>();
			if (fora) {
				foraDoSetorCount++;
				alertas.add("Ponto fora da área demarcada do setor");
			}

			String status;
			String erro = null;
			Long existenteId = null;

			if (feature.erroGeometria() != null) {
				status = "INVALIDO";
				erro = feature.erroGeometria();
				invalidos++;
			} else if (codigo == null) {
				status = "INVALIDO";
				erro = "Código ausente — verifique o mapeamento de atributos do Shapefile";
				invalidos++;
			} else if (!codigosLote.add(codigo)) {
				status = "DUPLICADO";
				erro = "Código repetido dentro do mesmo Shapefile";
				duplicados++;
			} else if (qrChave != null && !qrsLote.add(qrChave)) {
				status = "DUPLICADO";
				erro = "QR Code repetido dentro do mesmo Shapefile";
				duplicados++;
			} else {
				Papeleira existentePorCodigo = porCodigo.get(codigo);
				Papeleira existentePorQr = qrChave == null ? null : porQr.get(qrChave);

				if (existentePorCodigo != null && existentePorQr != null
					&& !existentePorCodigo.getId().equals(existentePorQr.getId())) {
					status = "DUPLICADO";
					erro = "Código pertence à papeleira " + existentePorCodigo.getCodigo()
						+ ", mas QR Code pertence à papeleira " + existentePorQr.getCodigo();
					duplicados++;
				} else if (existentePorCodigo == null && existentePorQr != null) {
					status = "DUPLICADO";
					erro = "QR Code já vinculado à papeleira " + existentePorQr.getCodigo();
					duplicados++;
				} else if (existentePorCodigo != null) {
					status = "ATUALIZAVEL";
					existenteId = existentePorCodigo.getId();
					alertas.add("Já cadastrada na empresa (só será atualizada se confirmado)");
					atualizaveis++;
				} else {
					status = "VALIDO";
					validos++;
				}
			}

			itens.add(new PapeleiraImportacaoItemPreviewResponse(
				feature.indice(),
				codigo,
				qr,
				normalizarOpcional(feature.endereco(), 255),
				normalizarOpcional(feature.bairro(), 120),
				normalizarOpcional(feature.lote(), 60),
				normalizarOpcional(feature.rpa(), 60),
				normalizarOpcional(feature.codigoContrato(), 80),
				lat,
				lng,
				wkt,
				status,
				fora,
				alertas,
				erro,
				existenteId
			));
		}

		return new PapeleiraImportacaoPreviewResponse(
			leitura.srcDetectado(),
			leitura.atributosDisponiveis(),
			setor.getId(),
			setor.getNome(),
			leitura.features().size(),
			validos,
			atualizaveis,
			duplicados,
			invalidos,
			foraDoSetorCount,
			itens
		);
	}

	@Transactional
	public PapeleiraImportacaoResultadoResponse confirmarImportacao(
		Long empresaId,
		PapeleiraImportacaoConfirmarRequest request
	) {
		garantirModuloHabilitado(empresaId);
		Empresa empresa = empresaAtiva(empresaId);
		Setor setor = buscarSetorPapeleiras(empresaId, request.setorId(), true);
		boolean atualizarExistentes = Boolean.TRUE.equals(request.atualizarExistentes());

		List<Papeleira> existentes = papeleiraRepository.findByEmpresaIdOrderByCodigoAsc(empresaId);
		Map<String, Papeleira> porCodigo = new HashMap<>();
		Map<String, Papeleira> porQr = new HashMap<>();
		for (Papeleira p : existentes) {
			porCodigo.put(p.getCodigo().toUpperCase(Locale.ROOT), p);
			if (p.getQrCode() != null && !p.getQrCode().isBlank()) {
				porQr.put(p.getQrCode().toUpperCase(Locale.ROOT), p);
			}
		}

		Set<String> codigosLote = new HashSet<>();
		Set<String> qrsLote = new HashSet<>();
		List<PapeleiraImportacaoResultadoResponse.Item> resultados = new ArrayList<>();
		int incluidos = 0;
		int atualizados = 0;
		int rejeitados = 0;

		for (PapeleiraImportacaoConfirmarRequest.Item item : request.itens()) {
			String codigo = normalizarCodigoFeature(item.codigo());
			String qr = normalizarOpcional(item.qrCode(), 160);
			String qrChave = qr == null ? null : qr.toUpperCase(Locale.ROOT);

			if (codigo == null) {
				rejeitados++;
				resultados.add(new PapeleiraImportacaoResultadoResponse.Item(
					item.indice(), item.codigo(), qr, "REJEITADO", null, "Código inválido"
				));
				continue;
			}
			Point ponto;
			try {
				ponto = GeometriaWkt.pontoDe(item.latitude(), item.longitude());
			} catch (RegraNegocioException ex) {
				rejeitados++;
				resultados.add(new PapeleiraImportacaoResultadoResponse.Item(
					item.indice(), codigo, qr, "REJEITADO", null, ex.getMessage()
				));
				continue;
			}

			if (!codigosLote.add(codigo)) {
				rejeitados++;
				resultados.add(new PapeleiraImportacaoResultadoResponse.Item(
					item.indice(), codigo, qr, "REJEITADO", null, "Código duplicado no lote"
				));
				continue;
			}
			if (qrChave != null && !qrsLote.add(qrChave)) {
				rejeitados++;
				resultados.add(new PapeleiraImportacaoResultadoResponse.Item(
					item.indice(), codigo, qr, "REJEITADO", null, "QR Code duplicado no lote"
				));
				continue;
			}

			Papeleira existentePorCodigo = porCodigo.get(codigo);
			Papeleira existentePorQr = qrChave == null ? null : porQr.get(qrChave);

			if (existentePorCodigo != null && existentePorQr != null
				&& !existentePorCodigo.getId().equals(existentePorQr.getId())) {
				rejeitados++;
				resultados.add(new PapeleiraImportacaoResultadoResponse.Item(
					item.indice(), codigo, qr, "REJEITADO", null,
					"Conflito entre código e QR Code já cadastrados em papeleiras diferentes"
				));
				continue;
			}
			if (existentePorCodigo == null && existentePorQr != null) {
				rejeitados++;
				resultados.add(new PapeleiraImportacaoResultadoResponse.Item(
					item.indice(), codigo, qr, "REJEITADO", null,
					"QR Code já vinculado à papeleira " + existentePorQr.getCodigo()
				));
				continue;
			}

			if (existentePorCodigo != null) {
				if (!atualizarExistentes) {
					rejeitados++;
					resultados.add(new PapeleiraImportacaoResultadoResponse.Item(
						item.indice(), codigo, qr, "REJEITADO", existentePorCodigo.getId(),
						"Papeleira já cadastrada (atualização não autorizada)"
					));
					continue;
				}
				String qrAnterior = existentePorCodigo.getQrCode();
				double latAnterior = existentePorCodigo.getGeom().getY();
				double lngAnterior = existentePorCodigo.getGeom().getX();

				if (qrAnterior != null && !qrAnterior.isBlank()) {
					porQr.remove(qrAnterior.toUpperCase(Locale.ROOT));
				}
				existentePorCodigo.setSetor(setor);
				existentePorCodigo.setQrCode(qr);
				existentePorCodigo.setGeom(ponto);
				existentePorCodigo.setEndereco(normalizarOpcional(item.endereco(), 255));
				existentePorCodigo.setBairro(normalizarOpcional(item.bairro(), 120));
				existentePorCodigo.setLote(normalizarOpcional(item.lote(), 60));
				existentePorCodigo.setRpa(normalizarOpcional(item.rpa(), 60));
				existentePorCodigo.setCodigoContrato(normalizarOpcional(item.codigoContrato(), 80));
				existentePorCodigo.setObservacoes(normalizarOpcional(item.observacoes(), 500));
				papeleiraRepository.save(existentePorCodigo);
				if (qrChave != null) {
					porQr.put(qrChave, existentePorCodigo);
				}

				Map<String, Object> payloadItem = new LinkedHashMap<>();
				payloadItem.put("origem", "SHAPEFILE");
				payloadItem.put("codigo", codigo);
				payloadItem.put("qrCodeAnterior", qrAnterior);
				payloadItem.put("qrCode", qr);
				payloadItem.put("latitudeAnterior", latAnterior);
				payloadItem.put("longitudeAnterior", lngAnterior);
				payloadItem.put("latitude", ponto.getY());
				payloadItem.put("longitude", ponto.getX());
				auditoriaService.registrar(empresa, "PAPELEIRA_ATUALIZADA_SHAPEFILE", ENTIDADE_AUDITORIA, existentePorCodigo.getId(), payloadItem);

				atualizados++;
				resultados.add(new PapeleiraImportacaoResultadoResponse.Item(
					item.indice(), codigo, qr, "ATUALIZADO", existentePorCodigo.getId(), null
				));
				continue;
			}

			Papeleira nova = new Papeleira();
			nova.setEmpresa(empresa);
			nova.setSetor(setor);
			nova.setCodigo(codigo);
			nova.setQrCode(qr);
			nova.setGeom(ponto);
			nova.setEndereco(normalizarOpcional(item.endereco(), 255));
			nova.setBairro(normalizarOpcional(item.bairro(), 120));
			nova.setLote(normalizarOpcional(item.lote(), 60));
			nova.setRpa(normalizarOpcional(item.rpa(), 60));
			nova.setCodigoContrato(normalizarOpcional(item.codigoContrato(), 80));
			nova.setObservacoes(normalizarOpcional(item.observacoes(), 500));
			nova.setCondicaoFisica(CondicaoFisicaPapeleira.NAO_AVALIADA);
			nova.setAtivo(true);
			papeleiraRepository.save(nova);
			porCodigo.put(codigo, nova);
			if (qrChave != null) {
				porQr.put(qrChave, nova);
			}

			Map<String, Object> payloadItem = new LinkedHashMap<>();
			payloadItem.put("origem", "SHAPEFILE");
			payloadItem.put("codigo", codigo);
			payloadItem.put("qrCode", qr);
			payloadItem.put("setorId", setor.getId());
			payloadItem.put("latitude", ponto.getY());
			payloadItem.put("longitude", ponto.getX());
			auditoriaService.registrar(empresa, "PAPELEIRA_IMPORTADA_SHAPEFILE", ENTIDADE_AUDITORIA, nova.getId(), payloadItem);

			incluidos++;
			resultados.add(new PapeleiraImportacaoResultadoResponse.Item(
				item.indice(), codigo, qr, "INCLUIDO", nova.getId(), null
			));
		}

		Map<String, Object> resumo = new LinkedHashMap<>();
		resumo.put("setorId", setor.getId());
		resumo.put("atualizarExistentes", atualizarExistentes);
		resumo.put("recebidos", request.itens().size());
		resumo.put("incluidos", incluidos);
		resumo.put("atualizados", atualizados);
		resumo.put("rejeitados", rejeitados);
		auditoriaService.registrar(empresa, "PAPELEIRA_IMPORTACAO_LOTE", "Setor", setor.getId(), resumo);
		LOGGER.info(
			"Importação de papeleiras confirmada: empresaId={}, setorId={}, incluidos={}, atualizados={}, rejeitados={}",
			empresaId, setor.getId(), incluidos, atualizados, rejeitados
		);
		return new PapeleiraImportacaoResultadoResponse(
			request.itens().size(),
			incluidos,
			atualizados,
			rejeitados,
			resultados
		);
	}

	@Transactional(readOnly = true)
	public Papeleira buscarEntidade(Long empresaId, Long id) {
		return papeleiraRepository.findByIdAndEmpresaId(id, empresaId)
			.orElseThrow(() -> new RecursoNaoEncontradoException("Papeleira não encontrada"));
	}

	public void garantirModuloHabilitado(Long empresaId) {
		if (!empresaModuloRepository.existsModuloHabilitado(empresaId, CODIGO_MODULO)) {
			throw new AccessDeniedException("Módulo Papeleiras não está habilitado para esta empresa");
		}
	}

	private Specification<Papeleira> comFiltros(
		Long empresaId,
		String busca,
		String codigo,
		String qrCode,
		Long setorId,
		Boolean ativo,
		String codigoContrato
	) {
		return (root, query, cb) -> {
			List<Predicate> predicados = new ArrayList<>();
			predicados.add(cb.equal(root.get("empresa").get("id"), empresaId));
			if (setorId != null) {
				predicados.add(cb.equal(root.get("setor").get("id"), setorId));
			}
			if (ativo != null) {
				predicados.add(cb.equal(root.get("ativo"), ativo));
			}
			if (codigo != null && !codigo.isBlank()) {
				predicados.add(cb.like(cb.lower(root.get("codigo")), "%" + codigo.strip().toLowerCase(Locale.ROOT) + "%"));
			}
			if (qrCode != null && !qrCode.isBlank()) {
				predicados.add(cb.like(cb.lower(root.get("qrCode")), "%" + qrCode.strip().toLowerCase(Locale.ROOT) + "%"));
			}
			if (codigoContrato != null && !codigoContrato.isBlank()) {
				predicados.add(cb.like(
					cb.lower(root.get("codigoContrato")),
					"%" + codigoContrato.strip().toLowerCase(Locale.ROOT) + "%"
				));
			}
			if (busca != null && !busca.isBlank()) {
				String termo = "%" + busca.strip().toLowerCase(Locale.ROOT) + "%";
				predicados.add(cb.or(
					cb.like(cb.lower(root.get("codigo")), termo),
					cb.like(cb.lower(root.get("qrCode")), termo),
					cb.like(cb.lower(root.get("endereco")), termo),
					cb.like(cb.lower(root.get("bairro")), termo)
				));
			}
			return cb.and(predicados.toArray(new Predicate[0]));
		};
	}

	private Empresa empresaAtiva(Long empresaId) {
		Empresa empresa = empresaService.buscarEntidade(empresaId);
		if (!empresa.isAtivo()) {
			throw new RegraNegocioException("Empresa inativa");
		}
		return empresa;
	}

	private Setor buscarSetorPapeleiras(Long empresaId, Long setorId, boolean exigirAtivo) {
		Setor setor = setorService.buscarEntidade(empresaId, setorId);
		if (exigirAtivo && !setor.isAtivo()) {
			throw new RegraNegocioException("Setor informado está inativo");
		}
		if (setor.getModulo() == null || !CODIGO_MODULO.equalsIgnoreCase(setor.getModulo().getCodigo())) {
			throw new RegraNegocioException("Selecione um setor vinculado ao serviço Coleta de Papeleiras");
		}
		return setor;
	}

	private void garantirCodigoUnico(Long empresaId, String codigo, Long idAtual) {
		boolean existe = idAtual == null
			? papeleiraRepository.existsByEmpresaIdAndCodigoIgnoreCase(empresaId, codigo)
			: papeleiraRepository.existsByEmpresaIdAndCodigoIgnoreCaseAndIdNot(empresaId, codigo, idAtual);
		if (existe) {
			throw new ConflitoNegocioException("Já existe papeleira com este código na empresa");
		}
	}

	private void garantirQrUnico(Long empresaId, String qrCode, Long idAtual) {
		boolean existe = idAtual == null
			? papeleiraRepository.existsByEmpresaIdAndQrCodeIgnoreCase(empresaId, qrCode)
			: papeleiraRepository.existsByEmpresaIdAndQrCodeIgnoreCaseAndIdNot(empresaId, qrCode, idAtual);
		if (existe) {
			throw new ConflitoNegocioException("Já existe papeleira com este QR Code na empresa");
		}
	}

	private Point resolverPonto(PapeleiraRequest request) {
		if (request.latitude() != null && request.longitude() != null) {
			return GeometriaWkt.pontoDe(request.latitude(), request.longitude());
		}
		if (request.geomWkt() != null && !request.geomWkt().isBlank()) {
			return GeometriaWkt.pointDeWkt(request.geomWkt());
		}
		throw new RegraNegocioException("Informe a localização da papeleira (latitude/longitude ou ponto no mapa)");
	}

	private void aplicarAtributosDescritivos(Papeleira papeleira, PapeleiraRequest request) {
		papeleira.setEndereco(normalizarOpcional(request.endereco(), 255));
		papeleira.setBairro(normalizarOpcional(request.bairro(), 120));
		papeleira.setLote(normalizarOpcional(request.lote(), 60));
		papeleira.setRpa(normalizarOpcional(request.rpa(), 60));
		papeleira.setCodigoContrato(normalizarOpcional(request.codigoContrato(), 80));
		papeleira.setDataInstalacao(request.dataInstalacao());
		papeleira.setObservacoes(normalizarOpcional(request.observacoes(), 500));
	}

	private static boolean pontoForaDoSetor(Setor setor, Point ponto) {
		if (setor.getGeom() == null || setor.getGeom().isEmpty() || ponto == null) {
			return false;
		}
		return !setor.getGeom().covers(ponto);
	}

	private static String normalizarObrigatorioUpper(String valor, String mensagem, int maxLen) {
		if (valor == null || valor.isBlank()) {
			throw new RegraNegocioException(mensagem);
		}
		String limpo = valor.strip().toUpperCase(Locale.ROOT);
		if (limpo.length() > maxLen) {
			throw new RegraNegocioException("Valor excede o limite de " + maxLen + " caracteres");
		}
		return limpo;
	}

	private static String normalizarCodigoFeature(String valor) {
		if (valor == null || valor.isBlank()) {
			return null;
		}
		String limpo = valor.strip().toUpperCase(Locale.ROOT);
		return limpo.length() > 80 ? limpo.substring(0, 80) : limpo;
	}

	private static String normalizarOpcional(String valor, int maxLen) {
		if (valor == null || valor.isBlank()) {
			return null;
		}
		String limpo = valor.strip();
		return limpo.length() > maxLen ? limpo.substring(0, maxLen) : limpo;
	}

	private ShapefilePapeleiraFeature.Leitura lerShapefileZip(
		MultipartFile arquivo,
		ShapefilePapeleiraFeature.MapeamentoAtributos mapeamento,
		String charset
	) {
		if (arquivo == null || arquivo.isEmpty()) {
			throw new RegraNegocioException("Envie um ZIP contendo o shapefile (.shp, .shx, .dbf, .prj)");
		}
		String nome = arquivo.getOriginalFilename() == null ? "" : arquivo.getOriginalFilename().toLowerCase(Locale.ROOT);
		if (!nome.endsWith(".zip")) {
			throw new RegraNegocioException("Envie um arquivo .zip com o shapefile de pontos");
		}
		Path temp = null;
		try {
			temp = Files.createTempDirectory("gop-pap-shp-");
			Path shp;
			try (var in = arquivo.getInputStream()) {
				shp = ShapefileZip.extrair(in, temp);
			}
			return ShapefilePapeleiraParser.ler(shp, mapeamento, charset);
		} catch (IOException exception) {
			throw new RegraNegocioException("Falha ao processar o ZIP do shapefile");
		} finally {
			apagarDiretorio(temp);
		}
	}

	private static void apagarDiretorio(Path diretorio) {
		if (diretorio == null || !Files.exists(diretorio)) {
			return;
		}
		try (var stream = Files.walk(diretorio)) {
			stream.sorted((a, b) -> b.compareTo(a)).forEach(path -> {
				try {
					Files.deleteIfExists(path);
				} catch (IOException ignored) {
					// temp
				}
			});
		} catch (IOException ignored) {
			// temp
		}
	}

	private PapeleiraResponse paraResponse(Papeleira papeleira) {
		Setor setor = papeleira.getSetor();
		Point ponto = papeleira.getGeom();
		return new PapeleiraResponse(
			papeleira.getId(),
			setor.getId(),
			setor.getNome(),
			setor.getCodigo(),
			papeleira.getCodigo(),
			papeleira.getQrCode(),
			ponto.getY(),
			ponto.getX(),
			GeometriaWkt.paraWkt(ponto),
			GeometriaWkt.paraGeoJson(ponto),
			pontoForaDoSetor(setor, ponto),
			papeleira.getEndereco(),
			papeleira.getBairro(),
			papeleira.getLote(),
			papeleira.getRpa(),
			papeleira.getCodigoContrato(),
			papeleira.getDataInstalacao(),
			papeleira.getCondicaoFisica(),
			papeleira.getObservacoes(),
			papeleira.isAtivo(),
			papeleira.getMotivoInativacao(),
			papeleira.getInativadaEm(),
			papeleira.getCriadoEm(),
			papeleira.getAtualizadoEm()
		);
	}

	private PapeleiraAuditoriaResponse paraAuditoriaResponse(AuditoriaLog log) {
		return new PapeleiraAuditoriaResponse(
			log.getId(),
			log.getAcao(),
			log.getOcorridoEm(),
			log.getUsuario() == null ? null : log.getUsuario().getId(),
			log.getUsuario() == null ? null : log.getUsuario().getNome(),
			log.getPayload()
		);
	}
}
