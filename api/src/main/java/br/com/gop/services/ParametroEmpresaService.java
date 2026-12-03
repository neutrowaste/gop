package br.com.gop.services;

import br.com.gop.models.Empresa;
import br.com.gop.models.ParametroEmpresa;
import br.com.gop.models.ParametroEmpresaRequest;
import br.com.gop.models.ParametroEmpresaResponse;
import br.com.gop.repositories.ParametroEmpresaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Limiares e regras operacionais configuráveis por empresa (Varrição RN-001 e
 * Papeleiras PAP-001 WEB-10), evitando hardcode no motor.
 */
@Service
@Profile("postgres")
public class ParametroEmpresaService {

	private static final Logger LOGGER = LoggerFactory.getLogger(ParametroEmpresaService.class);

	// Varrição (RN-001)
	public static final String COBERTURA_MINIMA_PCT = "cobertura_minima_pct";
	public static final String SNAP_BUFFER_METROS = "snap_buffer_metros";
	public static final String SILENCIO_GPS_MINUTOS = "silencio_gps_minutos";
	public static final String TOLERANCIA_SINAL_MINUTOS = "tolerancia_sinal_minutos";
	public static final String VELOCIDADE_MAXIMA_KMH = "velocidade_maxima_kmh";

	// Papeleiras (PAP-001 WEB-10)
	public static final String PAPELEIRA_RAIO_PROXIMIDADE_METROS = "papeleira_raio_proximidade_metros";
	public static final String PAPELEIRA_PRECISAO_MAXIMA_GPS_METROS = "papeleira_precisao_maxima_gps_metros";
	public static final String PAPELEIRA_BLOQUEAR_FORA_RAIO = "papeleira_bloquear_fora_raio";
	public static final String PAPELEIRA_EXIGIR_QR_CODE = "papeleira_exigir_qr_code";
	public static final String PAPELEIRA_DIAS_AVISO_VENCIMENTO = "papeleira_dias_aviso_vencimento";
	public static final String PAPELEIRA_DESTINATARIOS_ALERTA = "papeleira_destinatarios_alerta";

	private record DefinicaoParametro(String chave, String valorPadrao, String tipo, String descricao, String escopo) {
	}

	private static final List<DefinicaoParametro> DEFINICOES = List.of(
		new DefinicaoParametro(
			COBERTURA_MINIMA_PCT, "80.0", "NUMERO",
			"Percentual mínimo (0-100) do trecho para ser considerado EXECUTADO", "VARRIACAO"
		),
		new DefinicaoParametro(
			SNAP_BUFFER_METROS, "25.0", "NUMERO",
			"Distância máxima (metros) do eixo do trecho para uma posição ser válida", "VARRIACAO"
		),
		new DefinicaoParametro(
			SILENCIO_GPS_MINUTOS, "60.0", "NUMERO",
			"Minutos sem transmissão do GPS para caracterizar falha (RN-001: >= 60)", "VARRIACAO"
		),
		new DefinicaoParametro(
			TOLERANCIA_SINAL_MINUTOS, "30.0", "NUMERO",
			"Minutos de tolerância de perda de sinal antes do silêncio contar", "VARRIACAO"
		),
		new DefinicaoParametro(
			VELOCIDADE_MAXIMA_KMH, "5.0", "NUMERO",
			"Velocidade máxima (km/h) considerada compatível com varrição", "VARRIACAO"
		),
		new DefinicaoParametro(
			PAPELEIRA_RAIO_PROXIMIDADE_METROS, "50", "NUMERO",
			"Raio máximo (metros) entre o celular em campo e a papeleira para validação de proximidade", "PAPELEIRAS"
		),
		new DefinicaoParametro(
			PAPELEIRA_PRECISAO_MAXIMA_GPS_METROS, "35", "NUMERO",
			"Precisão máxima aceita (metros) na leitura de GPS do celular durante a vistoria", "PAPELEIRAS"
		),
		new DefinicaoParametro(
			PAPELEIRA_BLOQUEAR_FORA_RAIO, "false", "BOOLEANO",
			"Quando ativo, impede concluir atendimento fora do raio de proximidade; inativo apenas registra alerta", "PAPELEIRAS"
		),
		new DefinicaoParametro(
			PAPELEIRA_EXIGIR_QR_CODE, "false", "BOOLEANO",
			"Quando ativo, exige leitura de QR Code em campo; inativo permite selecionar papeleira próxima pelo código", "PAPELEIRAS"
		),
		new DefinicaoParametro(
			PAPELEIRA_DIAS_AVISO_VENCIMENTO, "3", "NUMERO",
			"Quantidade padrão de dias antes do vencimento para sinalizar alerta de papeleira a vencer", "PAPELEIRAS"
		),
		new DefinicaoParametro(
			PAPELEIRA_DESTINATARIOS_ALERTA, "", "TEXTO",
			"Destinatários (e-mails ou perfis separados por vírgula) dos alertas de vencimento e atraso", "PAPELEIRAS"
		)
	);

	private static final Map<String, DefinicaoParametro> POR_CHAVE = criarMapaDefinicoes();

	public static final List<String> CHAVES_CONHECIDAS = DEFINICOES.stream().map(DefinicaoParametro::chave).toList();
	public static final List<String> CHAVES_PAPELEIRAS = DEFINICOES.stream()
		.filter(def -> "PAPELEIRAS".equals(def.escopo()))
		.map(DefinicaoParametro::chave)
		.toList();

	private final EmpresaService empresaService;
	private final ParametroEmpresaRepository parametroEmpresaRepository;
	private final AuditoriaService auditoriaService;

	public ParametroEmpresaService(
		EmpresaService empresaService,
		ParametroEmpresaRepository parametroEmpresaRepository,
		AuditoriaService auditoriaService
	) {
		this.empresaService = empresaService;
		this.parametroEmpresaRepository = parametroEmpresaRepository;
		this.auditoriaService = auditoriaService;
	}

	@Transactional(readOnly = true)
	public List<ParametroEmpresaResponse> listar(Long empresaId) {
		return listarPorChaves(empresaId, CHAVES_CONHECIDAS);
	}

	@Transactional(readOnly = true)
	public List<ParametroEmpresaResponse> listarPapeleiras(Long empresaId) {
		return listarPorChaves(empresaId, CHAVES_PAPELEIRAS);
	}

	private List<ParametroEmpresaResponse> listarPorChaves(Long empresaId, List<String> chaves) {
		empresaService.buscarEntidade(empresaId);
		Map<String, ParametroEmpresa> configurados = new LinkedHashMap<>();
		for (ParametroEmpresa parametro : parametroEmpresaRepository.findByEmpresaIdOrderByChaveAsc(empresaId)) {
			configurados.put(parametro.getChave(), parametro);
		}
		return chaves.stream()
			.map(chave -> {
				DefinicaoParametro def = POR_CHAVE.get(chave);
				ParametroEmpresa existente = configurados.get(chave);
				if (existente != null && existente.isAtivo()) {
					return new ParametroEmpresaResponse(
						chave,
						existente.getValor(),
						def.tipo(),
						existente.getDescricao() != null && !existente.getDescricao().isBlank()
							? existente.getDescricao()
							: def.descricao(),
						false,
						true
					);
				}
				return new ParametroEmpresaResponse(
					chave,
					def.valorPadrao(),
					def.tipo(),
					def.descricao(),
					true,
					true
				);
			})
			.toList();
	}

	@Transactional
	public ParametroEmpresaResponse definir(Long empresaId, String chave, ParametroEmpresaRequest request) {
		Empresa empresa = empresaAtiva(empresaId);
		DefinicaoParametro def = validarChaveConhecida(chave);
		String valorNormalizado = validarENormalizarValor(def, request.valor());

		ParametroEmpresa parametro = parametroEmpresaRepository
			.findByEmpresaIdAndChave(empresaId, def.chave())
			.orElseGet(() -> {
				ParametroEmpresa novo = new ParametroEmpresa();
				novo.setEmpresa(empresa);
				novo.setChave(def.chave());
				return novo;
			});
		parametro.setValor(valorNormalizado);
		parametro.setTipo(def.tipo());
		parametro.setDescricao(
			request.descricao() != null && !request.descricao().isBlank()
				? request.descricao().strip()
				: def.descricao()
		);
		parametro.setAtivo(true);
		parametroEmpresaRepository.save(parametro);

		auditoriaService.registrar(
			empresa,
			"PARAMETRO_EMPRESA_DEFINIDO",
			"ParametroEmpresa",
			parametro.getId(),
			Map.of("chave", def.chave(), "valor", parametro.getValor())
		);
		LOGGER.info("Parâmetro definido: empresaId={}, chave={}, valor={}", empresaId, def.chave(), parametro.getValor());
		return new ParametroEmpresaResponse(
			def.chave(),
			parametro.getValor(),
			parametro.getTipo(),
			parametro.getDescricao(),
			false,
			true
		);
	}

	@Transactional
	public void restaurarPadrao(Long empresaId, String chave) {
		Empresa empresa = empresaAtiva(empresaId);
		DefinicaoParametro def = validarChaveConhecida(chave);
		parametroEmpresaRepository.findByEmpresaIdAndChaveAndAtivoTrue(empresaId, def.chave())
			.ifPresent(parametro -> {
				parametro.setAtivo(false);
				parametroEmpresaRepository.save(parametro);
				auditoriaService.registrar(
					empresa,
					"PARAMETRO_EMPRESA_RESTAURADO",
					"ParametroEmpresa",
					parametro.getId(),
					Map.of("chave", def.chave())
				);
				LOGGER.info("Parâmetro restaurado ao padrão: empresaId={}, chave={}", empresaId, def.chave());
			});
	}

	// Leitura tipada — Varrição
	@Transactional(readOnly = true)
	public double coberturaMinimaPercentual(Long empresaId) {
		return obterNumero(empresaId, COBERTURA_MINIMA_PCT);
	}

	@Transactional(readOnly = true)
	public double snapBufferMetros(Long empresaId) {
		return obterNumero(empresaId, SNAP_BUFFER_METROS);
	}

	@Transactional(readOnly = true)
	public long silencioGpsMinutos(Long empresaId) {
		return (long) obterNumero(empresaId, SILENCIO_GPS_MINUTOS);
	}

	@Transactional(readOnly = true)
	public long toleranciaSinalMinutos(Long empresaId) {
		return (long) obterNumero(empresaId, TOLERANCIA_SINAL_MINUTOS);
	}

	@Transactional(readOnly = true)
	public double velocidadeMaximaKmh(Long empresaId) {
		return obterNumero(empresaId, VELOCIDADE_MAXIMA_KMH);
	}

	// Leitura tipada — Papeleiras
	@Transactional(readOnly = true)
	public double papeleiraRaioProximidadeMetros(Long empresaId) {
		return obterNumero(empresaId, PAPELEIRA_RAIO_PROXIMIDADE_METROS);
	}

	@Transactional(readOnly = true)
	public double papeleiraPrecisaoMaximaGpsMetros(Long empresaId) {
		return obterNumero(empresaId, PAPELEIRA_PRECISAO_MAXIMA_GPS_METROS);
	}

	@Transactional(readOnly = true)
	public boolean papeleiraBloquearForaRaio(Long empresaId) {
		return obterBooleano(empresaId, PAPELEIRA_BLOQUEAR_FORA_RAIO);
	}

	@Transactional(readOnly = true)
	public boolean papeleiraExigirQrCode(Long empresaId) {
		return obterBooleano(empresaId, PAPELEIRA_EXIGIR_QR_CODE);
	}

	@Transactional(readOnly = true)
	public int papeleiraDiasAvisoVencimento(Long empresaId) {
		return (int) Math.max(0, Math.round(obterNumero(empresaId, PAPELEIRA_DIAS_AVISO_VENCIMENTO)));
	}

	@Transactional(readOnly = true)
	public String papeleiraDestinatariosAlerta(Long empresaId) {
		return obterTexto(empresaId, PAPELEIRA_DESTINATARIOS_ALERTA);
	}

	private double obterNumero(Long empresaId, String chave) {
		return parametroEmpresaRepository.findByEmpresaIdAndChaveAndAtivoTrue(empresaId, chave)
			.map(ParametroEmpresa::getValor)
			.map(this::converterNumero)
			.orElseGet(() -> converterNumero(POR_CHAVE.get(chave).valorPadrao()));
	}

	private boolean obterBooleano(Long empresaId, String chave) {
		return parametroEmpresaRepository.findByEmpresaIdAndChaveAndAtivoTrue(empresaId, chave)
			.map(ParametroEmpresa::getValor)
			.map(this::converterBooleano)
			.orElseGet(() -> converterBooleano(POR_CHAVE.get(chave).valorPadrao()));
	}

	private String obterTexto(Long empresaId, String chave) {
		return parametroEmpresaRepository.findByEmpresaIdAndChaveAndAtivoTrue(empresaId, chave)
			.map(ParametroEmpresa::getValor)
			.orElseGet(() -> POR_CHAVE.get(chave).valorPadrao());
	}

	private double converterNumero(String valor) {
		try {
			double parsed = Double.parseDouble(valor.replace(',', '.').strip());
			if (!Double.isFinite(parsed) || parsed < 0) {
				throw new RegraNegocioException("Valor numérico do parâmetro deve ser maior ou igual a zero");
			}
			return parsed;
		} catch (NumberFormatException exception) {
			throw new RegraNegocioException("Valor de parâmetro inválido: " + valor);
		}
	}

	private boolean converterBooleano(String valor) {
		String normalizado = valor == null ? "" : valor.strip().toLowerCase(Locale.ROOT);
		if ("true".equals(normalizado) || "1".equals(normalizado) || "sim".equals(normalizado)) {
			return true;
		}
		if ("false".equals(normalizado) || "0".equals(normalizado) || "nao".equals(normalizado) || "não".equals(normalizado)) {
			return false;
		}
		throw new RegraNegocioException("Valor booleano inválido (use true ou false): " + valor);
	}

	private String validarENormalizarValor(DefinicaoParametro def, String valor) {
		if ("NUMERO".equals(def.tipo())) {
			double num = converterNumero(valor);
			return num == Math.rint(num) ? String.valueOf((long) num) : String.valueOf(num);
		}
		if ("BOOLEANO".equals(def.tipo())) {
			return String.valueOf(converterBooleano(valor));
		}
		return valor == null ? "" : valor.strip();
	}

	private DefinicaoParametro validarChaveConhecida(String chave) {
		String normalizada = chave == null ? "" : chave.strip().toLowerCase(Locale.ROOT);
		DefinicaoParametro def = POR_CHAVE.get(normalizada);
		if (def == null) {
			throw new RegraNegocioException("Parâmetro desconhecido: " + chave);
		}
		return def;
	}

	private Empresa empresaAtiva(Long empresaId) {
		Empresa empresa = empresaService.buscarEntidade(empresaId);
		if (!empresa.isAtivo()) {
			throw new RegraNegocioException("Empresa inativa");
		}
		return empresa;
	}

	private static Map<String, DefinicaoParametro> criarMapaDefinicoes() {
		Map<String, DefinicaoParametro> mapa = new LinkedHashMap<>();
		for (DefinicaoParametro def : DEFINICOES) {
			mapa.put(def.chave(), def);
		}
		return Map.copyOf(mapa);
	}
}
