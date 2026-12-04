package br.com.gop.controllers;

import br.com.gop.models.PapeleiraDemandaCancelarRequest;
import br.com.gop.models.PapeleiraDemandaReprogramarRequest;
import br.com.gop.models.PapeleiraDemandaResponse;
import br.com.gop.models.PlanejamentoPapeleiraCancelarRequest;
import br.com.gop.models.PlanejamentoPapeleiraRequest;
import br.com.gop.models.PlanejamentoPapeleiraResponse;
import br.com.gop.models.StatusDemandaPapeleira;
import br.com.gop.models.StatusPlanejamentoPapeleira;
import br.com.gop.models.TipoServicoPapeleira;
import br.com.gop.security.SegurancaContexto;
import br.com.gop.security.UsuarioTokenPrincipal;
import br.com.gop.services.PapeleiraService;
import br.com.gop.services.PlanejamentoPapeleiraService;
import br.com.gop.services.UsuarioModuloService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Planejamento e gestão de demandas de Papeleiras (PAP-001 Etapa 3 — WEB-11 a WEB-15).
 */
@RestController
@RequestMapping("/v1/org/papeleiras")
@Profile("postgres")
@PreAuthorize("isAuthenticated()")
public class PlanejamentoPapeleiraController {

	private final PlanejamentoPapeleiraService planejamentoService;
	private final PapeleiraService papeleiraService;
	private final UsuarioModuloService usuarioModuloService;

	public PlanejamentoPapeleiraController(
		PlanejamentoPapeleiraService planejamentoService,
		PapeleiraService papeleiraService,
		UsuarioModuloService usuarioModuloService
	) {
		this.planejamentoService = planejamentoService;
		this.papeleiraService = papeleiraService;
		this.usuarioModuloService = usuarioModuloService;
	}

	@GetMapping("/planejamentos")
	public List<PlanejamentoPapeleiraResponse> listarPlanejamentos(
		@RequestParam(required = false) Long setorId,
		@RequestParam(required = false) StatusPlanejamentoPapeleira status,
		@RequestParam(required = false) TipoServicoPapeleira tipoServico,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim
	) {
		Long empresaId = autorizarModulo();
		return planejamentoService.listarPlanejamentos(empresaId, setorId, status, tipoServico, dataInicio, dataFim);
	}

	@GetMapping("/planejamentos/{id}")
	public PlanejamentoPapeleiraResponse buscarPlanejamento(@PathVariable Long id) {
		Long empresaId = autorizarModulo();
		return planejamentoService.buscarPlanejamento(empresaId, id);
	}

	@GetMapping("/planejamentos/por-escala/{escalaId}")
	public ResponseEntity<PlanejamentoPapeleiraResponse> buscarPlanejamentoPorEscala(@PathVariable Long escalaId) {
		Long empresaId = autorizarModulo();
		return planejamentoService.buscarPlanejamentoPorEscala(empresaId, escalaId)
			.map(ResponseEntity::ok)
			.orElseGet(() -> ResponseEntity.noContent().build());
	}

	@PostMapping("/planejamentos")
	public ResponseEntity<PlanejamentoPapeleiraResponse> criarPlanejamento(
		@Valid @RequestBody PlanejamentoPapeleiraRequest request
	) {
		Long empresaId = autorizarModulo();
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(planejamentoService.criarPlanejamento(empresaId, request, usuarioId()));
	}

	@PostMapping("/planejamentos/{id}/publicar")
	public PlanejamentoPapeleiraResponse publicarPlanejamento(@PathVariable Long id) {
		Long empresaId = autorizarModulo();
		return planejamentoService.publicarPlanejamento(empresaId, id, usuarioId());
	}

	@PostMapping("/planejamentos/{id}/cancelar")
	public PlanejamentoPapeleiraResponse cancelarPlanejamento(
		@PathVariable Long id,
		@Valid @RequestBody PlanejamentoPapeleiraCancelarRequest request
	) {
		Long empresaId = autorizarModulo();
		return planejamentoService.cancelarPlanejamento(empresaId, id, request.motivo(), usuarioId());
	}

	@GetMapping("/demandas")
	public List<PapeleiraDemandaResponse> listarDemandas(
		@RequestParam(required = false) Long planejamentoId,
		@RequestParam(required = false) Long setorId,
		@RequestParam(required = false) Long papeleiraId,
		@RequestParam(required = false) Long supervisorUsuarioId,
		@RequestParam(required = false) Boolean apenasMinhas,
		@RequestParam(required = false) TipoServicoPapeleira tipoServico,
		@RequestParam(required = false) StatusDemandaPapeleira status,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim
	) {
		Long empresaId = autorizarModulo();
		Long filtroSupervisor = Boolean.TRUE.equals(apenasMinhas) ? usuarioId() : supervisorUsuarioId;
		return planejamentoService.listarDemandas(
			empresaId,
			planejamentoId,
			setorId,
			papeleiraId,
			filtroSupervisor,
			tipoServico,
			status,
			dataInicio,
			dataFim
		);
	}

	@GetMapping("/demandas/{id}")
	public PapeleiraDemandaResponse buscarDemanda(@PathVariable Long id) {
		Long empresaId = autorizarModulo();
		return planejamentoService.buscarDemanda(empresaId, id);
	}

	@PostMapping("/demandas/{id}/reprogramar")
	public PapeleiraDemandaResponse reprogramarDemanda(
		@PathVariable Long id,
		@Valid @RequestBody PapeleiraDemandaReprogramarRequest request
	) {
		Long empresaId = autorizarModulo();
		return planejamentoService.reprogramarDemanda(empresaId, id, request, usuarioId());
	}

	@PostMapping("/demandas/{id}/cancelar")
	public PapeleiraDemandaResponse cancelarDemanda(
		@PathVariable Long id,
		@Valid @RequestBody PapeleiraDemandaCancelarRequest request
	) {
		Long empresaId = autorizarModulo();
		return planejamentoService.cancelarDemanda(empresaId, id, request.motivo(), usuarioId());
	}

	private Long autorizarModulo() {
		UsuarioTokenPrincipal principal = SegurancaContexto.principalAtual();
		Long empresaId = SegurancaContexto.empresaIdObrigatoria();
		papeleiraService.garantirModuloHabilitado(empresaId);
		boolean adminEmpresa = principal != null
			&& principal.papeis() != null
			&& principal.papeis().stream().anyMatch(papel -> "ADMIN_EMPRESA".equalsIgnoreCase(papel));
		if (!adminEmpresa
			&& (principal == null || !usuarioModuloService.possuiModuloLiberado(principal.usuarioId(), PapeleiraService.CODIGO_MODULO))) {
			throw new AccessDeniedException("Acesso negado ao módulo Coleta de Papeleiras");
		}
		return empresaId;
	}

	private Long usuarioId() {
		UsuarioTokenPrincipal principal = SegurancaContexto.principalAtual();
		return principal == null ? null : principal.usuarioId();
	}
}
