package br.com.gop.controllers;

import br.com.gop.models.PapeleiraAuditoriaResponse;
import br.com.gop.models.PapeleiraImportacaoConfirmarRequest;
import br.com.gop.models.PapeleiraImportacaoPreviewResponse;
import br.com.gop.models.PapeleiraImportacaoResultadoResponse;
import br.com.gop.models.PapeleiraInativarRequest;
import br.com.gop.models.PapeleiraPaginaResponse;
import br.com.gop.models.PapeleiraRequest;
import br.com.gop.models.PapeleiraResponse;
import br.com.gop.security.SegurancaContexto;
import br.com.gop.security.UsuarioTokenPrincipal;
import br.com.gop.services.PapeleiraService;
import br.com.gop.services.ShapefilePapeleiraFeature;
import br.com.gop.services.UsuarioModuloService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Cadastro base, importação Shapefile (Point) e auditoria de Papeleiras (PAP-001 Etapa 1).
 * Exige módulo COLETA_PAPELEIRAS habilitado para a empresa e liberado para o usuário.
 */
@RestController
@RequestMapping("/v1/org/papeleiras")
@Profile("postgres")
@PreAuthorize("isAuthenticated()")
public class PapeleiraController {

	private final PapeleiraService papeleiraService;
	private final UsuarioModuloService usuarioModuloService;

	public PapeleiraController(
		PapeleiraService papeleiraService,
		UsuarioModuloService usuarioModuloService
	) {
		this.papeleiraService = papeleiraService;
		this.usuarioModuloService = usuarioModuloService;
	}

	@GetMapping
	public PapeleiraPaginaResponse listar(
		@RequestParam(required = false) String busca,
		@RequestParam(required = false) String codigo,
		@RequestParam(required = false) String qrCode,
		@RequestParam(required = false) Long setorId,
		@RequestParam(required = false) Boolean ativo,
		@RequestParam(required = false) String codigoContrato,
		@RequestParam(required = false) Integer page,
		@RequestParam(required = false) Integer size
	) {
		Long empresaId = garantirAcessoModulo();
		return papeleiraService.listar(empresaId, busca, codigo, qrCode, setorId, ativo, codigoContrato, page, size);
	}

	@GetMapping("/{id}")
	public PapeleiraResponse buscar(@PathVariable Long id) {
		return papeleiraService.buscar(garantirAcessoModulo(), id);
	}

	@GetMapping("/{id}/auditoria")
	public List<PapeleiraAuditoriaResponse> listarAuditoria(@PathVariable Long id) {
		return papeleiraService.listarAuditoria(garantirAcessoModulo(), id);
	}

	@PostMapping
	public ResponseEntity<PapeleiraResponse> criar(@Valid @RequestBody PapeleiraRequest request) {
		PapeleiraResponse criada = papeleiraService.criar(garantirAcessoModulo(), request);
		return ResponseEntity.status(HttpStatus.CREATED).body(criada);
	}

	@PutMapping("/{id}")
	public PapeleiraResponse atualizar(@PathVariable Long id, @Valid @RequestBody PapeleiraRequest request) {
		return papeleiraService.atualizar(garantirAcessoModulo(), id, request);
	}

	@PatchMapping("/{id}")
	public PapeleiraResponse atualizarParcial(@PathVariable Long id, @Valid @RequestBody PapeleiraRequest request) {
		return papeleiraService.atualizar(garantirAcessoModulo(), id, request);
	}

	@PostMapping("/{id}/inativar")
	public PapeleiraResponse inativar(
		@PathVariable Long id,
		@Valid @RequestBody(required = false) PapeleiraInativarRequest request
	) {
		String motivo = request == null ? null : request.motivo();
		return papeleiraService.inativar(garantirAcessoModulo(), id, motivo);
	}

	@DeleteMapping("/{id}")
	public PapeleiraResponse desativar(
		@PathVariable Long id,
		@RequestParam(required = false) String motivo
	) {
		return papeleiraService.inativar(garantirAcessoModulo(), id, motivo);
	}

	@PostMapping(value = "/importacoes/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public PapeleiraImportacaoPreviewResponse preVisualizarImportacao(
		@RequestParam Long setorId,
		@RequestParam("arquivo") MultipartFile arquivo,
		@RequestParam(required = false) String atributoCodigo,
		@RequestParam(required = false) String atributoQr,
		@RequestParam(required = false) String atributoEndereco,
		@RequestParam(required = false) String atributoBairro,
		@RequestParam(required = false) String atributoLote,
		@RequestParam(required = false) String atributoRpa,
		@RequestParam(required = false) String atributoContrato,
		@RequestParam(required = false) String charset
	) {
		Long empresaId = garantirAcessoModulo();
		ShapefilePapeleiraFeature.MapeamentoAtributos mapa = new ShapefilePapeleiraFeature.MapeamentoAtributos(
			atributoCodigo,
			atributoQr,
			atributoEndereco,
			atributoBairro,
			atributoLote,
			atributoRpa,
			atributoContrato
		);
		return papeleiraService.preVisualizarImportacao(empresaId, setorId, arquivo, mapa, charset);
	}

	@PostMapping("/importacoes/confirmar")
	public PapeleiraImportacaoResultadoResponse confirmarImportacao(
		@Valid @RequestBody PapeleiraImportacaoConfirmarRequest request
	) {
		return papeleiraService.confirmarImportacao(garantirAcessoModulo(), request);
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
