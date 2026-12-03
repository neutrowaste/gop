package br.com.gop.controllers;

import br.com.gop.models.ChecklistModeloRequest;
import br.com.gop.models.ChecklistModeloResponse;
import br.com.gop.models.ChecklistVersaoRequest;
import br.com.gop.models.ChecklistVersaoResponse;
import br.com.gop.models.PapeleiraAlertaResponse;
import br.com.gop.models.PapeleiraPlanoLoteResponse;
import br.com.gop.models.PapeleiraPlanoLoteSetorRequest;
import br.com.gop.models.PapeleiraPlanoRequest;
import br.com.gop.models.PapeleiraPlanoResponse;
import br.com.gop.models.ParametroEmpresaRequest;
import br.com.gop.models.ParametroEmpresaResponse;
import br.com.gop.models.TipoServicoPapeleira;
import br.com.gop.security.OrgAuth;
import br.com.gop.security.SegurancaContexto;
import br.com.gop.security.UsuarioTokenPrincipal;
import br.com.gop.services.ChecklistPapeleiraService;
import br.com.gop.services.PapeleiraPlanoService;
import br.com.gop.services.PapeleiraService;
import br.com.gop.services.ParametroEmpresaService;
import br.com.gop.services.RegraNegocioException;
import br.com.gop.services.UsuarioModuloService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Configurações do módulo Papeleiras (PAP-001 Etapa 2 — WEB-06 a WEB-10):
 * planos de serviço/frequência, checklists versionados imutáveis, alertas e parâmetros.
 */
@RestController
@RequestMapping("/v1/org/papeleiras")
@Profile("postgres")
@PreAuthorize("isAuthenticated()")
public class PapeleiraConfigController {

	private final PapeleiraService papeleiraService;
	private final PapeleiraPlanoService planoService;
	private final ChecklistPapeleiraService checklistService;
	private final ParametroEmpresaService parametroEmpresaService;
	private final UsuarioModuloService usuarioModuloService;

	public PapeleiraConfigController(
		PapeleiraService papeleiraService,
		PapeleiraPlanoService planoService,
		ChecklistPapeleiraService checklistService,
		ParametroEmpresaService parametroEmpresaService,
		UsuarioModuloService usuarioModuloService
	) {
		this.papeleiraService = papeleiraService;
		this.planoService = planoService;
		this.checklistService = checklistService;
		this.parametroEmpresaService = parametroEmpresaService;
		this.usuarioModuloService = usuarioModuloService;
	}

	// -------- Planos de serviço e frequência (WEB-06 / WEB-07 / WEB-10) --------

	@GetMapping("/planos")
	public List<PapeleiraPlanoResponse> listarPlanos(
		@RequestParam(required = false) Long setorId,
		@RequestParam(required = false) Long papeleiraId,
		@RequestParam(required = false) TipoServicoPapeleira tipoServico,
		@RequestParam(required = false) Boolean somenteAtivos,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataReferencia
	) {
		return planoService.listar(garantirAcessoModulo(), setorId, papeleiraId, tipoServico, somenteAtivos, dataReferencia);
	}

	@PostMapping("/planos")
	public ResponseEntity<PapeleiraPlanoResponse> salvarPlano(@Valid @RequestBody PapeleiraPlanoRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(planoService.salvarIndividual(garantirAcessoModulo(), request));
	}

	@PutMapping("/planos/{id}")
	public PapeleiraPlanoResponse atualizarPlano(
		@PathVariable Long id,
		@Valid @RequestBody PapeleiraPlanoRequest request
	) {
		return planoService.atualizar(garantirAcessoModulo(), id, request);
	}

	@DeleteMapping("/planos/{id}")
	public ResponseEntity<Void> desativarPlano(@PathVariable Long id) {
		planoService.desativar(garantirAcessoModulo(), id);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/planos/aplicar-setor")
	public PapeleiraPlanoLoteResponse aplicarPlanoNoSetor(
		@Valid @RequestBody PapeleiraPlanoLoteSetorRequest request
	) {
		return planoService.aplicarEmLotePorSetor(garantirAcessoModulo(), request);
	}

	@GetMapping("/planos/alertas")
	public List<PapeleiraAlertaResponse> listarAlertas(
		@RequestParam(required = false) Long setorId,
		@RequestParam(required = false) TipoServicoPapeleira tipoServico,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataReferencia
	) {
		return planoService.listarAlertas(garantirAcessoModulo(), setorId, tipoServico, dataReferencia);
	}

	@PostMapping("/planos/{id}/registrar-aviso")
	public PapeleiraAlertaResponse registrarEnvioAviso(@PathVariable Long id) {
		return planoService.registrarEnvioAviso(garantirAcessoModulo(), id);
	}

	// -------- Checklists configuráveis e versionados (WEB-08 / WEB-09) --------

	@GetMapping("/checklists")
	public List<ChecklistModeloResponse> listarChecklists() {
		return checklistService.listarModelos(garantirAcessoModulo());
	}

	@GetMapping("/checklists/{id}")
	public ChecklistModeloResponse buscarChecklist(@PathVariable Long id) {
		return checklistService.buscarModelo(garantirAcessoModulo(), id);
	}

	@PostMapping("/checklists")
	public ResponseEntity<ChecklistModeloResponse> criarChecklist(@Valid @RequestBody ChecklistModeloRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(checklistService.criarModelo(garantirAcessoModulo(), request));
	}

	@PutMapping("/checklists/{id}")
	public ChecklistModeloResponse atualizarChecklist(
		@PathVariable Long id,
		@Valid @RequestBody ChecklistModeloRequest request
	) {
		return checklistService.atualizarModelo(garantirAcessoModulo(), id, request);
	}

	@PostMapping("/checklists/{modeloId}/versoes")
	public ResponseEntity<ChecklistVersaoResponse> criarNovaVersao(@PathVariable Long modeloId) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(checklistService.criarNovaVersao(garantirAcessoModulo(), modeloId));
	}

	@PutMapping("/checklists/{modeloId}/versoes/{versaoId}")
	public ChecklistVersaoResponse atualizarVersaoRascunho(
		@PathVariable Long modeloId,
		@PathVariable Long versaoId,
		@Valid @RequestBody ChecklistVersaoRequest request
	) {
		return checklistService.atualizarVersaoRascunho(garantirAcessoModulo(), modeloId, versaoId, request);
	}

	@PostMapping("/checklists/{modeloId}/versoes/{versaoId}/publicar")
	public ChecklistVersaoResponse publicarVersao(
		@PathVariable Long modeloId,
		@PathVariable Long versaoId
	) {
		Long empresaId = garantirAcessoModulo();
		Long usuarioId = SegurancaContexto.usuarioIdAtual();
		return checklistService.publicarVersao(empresaId, modeloId, versaoId, usuarioId);
	}

	// -------- Parâmetros operacionais de Papeleiras (WEB-10) --------

	@GetMapping("/parametros")
	public List<ParametroEmpresaResponse> listarParametrosPapeleiras() {
		return parametroEmpresaService.listarPapeleiras(garantirAcessoModulo());
	}

	@PutMapping("/parametros/{chave}")
	@PreAuthorize(OrgAuth.ADMIN_EMPRESA)
	public ParametroEmpresaResponse definirParametroPapeleira(
		@PathVariable String chave,
		@Valid @RequestBody ParametroEmpresaRequest request
	) {
		Long empresaId = garantirAcessoModulo();
		validarChavePapeleira(chave);
		return parametroEmpresaService.definir(empresaId, chave, request);
	}

	@DeleteMapping("/parametros/{chave}")
	@PreAuthorize(OrgAuth.ADMIN_EMPRESA)
	public ResponseEntity<Void> restaurarParametroPapeleira(@PathVariable String chave) {
		Long empresaId = garantirAcessoModulo();
		validarChavePapeleira(chave);
		parametroEmpresaService.restaurarPadrao(empresaId, chave);
		return ResponseEntity.noContent().build();
	}

	private void validarChavePapeleira(String chave) {
		String normalizada = chave == null ? "" : chave.strip().toLowerCase(java.util.Locale.ROOT);
		if (!ParametroEmpresaService.CHAVES_PAPELEIRAS.contains(normalizada)) {
			throw new RegraNegocioException("Parâmetro não pertence ao módulo Papeleiras: " + chave);
		}
	}

	private Long garantirAcessoModulo() {
		UsuarioTokenPrincipal principal = SegurancaContexto.principalAtual();
		Long empresaId = SegurancaContexto.empresaIdObrigatoria();
		papeleiraService.garantirModuloHabilitado(empresaId);
		boolean adminEmpresa = principal.papeis() != null && principal.papeis().stream()
			.anyMatch(papel -> "ADMIN_EMPRESA".equalsIgnoreCase(papel));
		if (!adminEmpresa
			&& !usuarioModuloService.possuiModuloLiberado(principal.usuarioId(), PapeleiraService.CODIGO_MODULO)) {
			throw new AccessDeniedException("Módulo Papeleiras não liberado para este usuário");
		}
		return empresaId;
	}
}
