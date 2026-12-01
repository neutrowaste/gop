package br.com.gop.controllers;

import br.com.gop.models.LocalOcorrenciaResponse;
import br.com.gop.models.OcorrenciaResolucaoRequest;
import br.com.gop.models.OcorrenciaResponse;
import br.com.gop.models.StatusOcorrencia;
import br.com.gop.models.TipoOcorrencia;
import br.com.gop.security.OrgAuth;
import br.com.gop.security.SegurancaContexto;
import br.com.gop.services.EvidenciaConteudo;
import br.com.gop.services.OcorrenciaService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

/**
 * Ocorrências automáticas do motor de Varrição (RN-001): ordem do plano
 * pulada e GPS em silêncio.
 */
@RestController
@RequestMapping("/v1/org/ocorrencias")
@Profile("postgres")
@PreAuthorize(OrgAuth.OCORRENCIAS)
public class OcorrenciaController {

	private final OcorrenciaService ocorrenciaService;

	public OcorrenciaController(OcorrenciaService ocorrenciaService) {
		this.ocorrenciaService = ocorrenciaService;
	}

	@GetMapping
	public List<OcorrenciaResponse> listar(
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
		@RequestParam(required = false) Long setorId,
		@RequestParam(required = false) StatusOcorrencia status,
		@RequestParam(required = false) TipoOcorrencia tipo
	) {
		return ocorrenciaService.listar(empresaId(), data, setorId, status, tipo);
	}

	@GetMapping("/{id}")
	public OcorrenciaResponse buscar(@PathVariable Long id) {
		return ocorrenciaService.buscar(empresaId(), id);
	}

	@GetMapping("/{id}/local")
	public LocalOcorrenciaResponse local(@PathVariable Long id) {
		return ocorrenciaService.local(empresaId(), id);
	}

	@PostMapping(value = "/{id}/resolver", consumes = MediaType.APPLICATION_JSON_VALUE)
	public OcorrenciaResponse resolver(@PathVariable Long id, @Valid @RequestBody OcorrenciaResolucaoRequest request) {
		return ocorrenciaService.resolver(empresaId(), id, request);
	}

	@PostMapping(value = "/{id}/resolver", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public OcorrenciaResponse resolverComFoto(
		@PathVariable Long id,
		@RequestParam StatusOcorrencia status,
		@RequestParam(required = false) String observacao,
		@RequestParam(required = false) MultipartFile foto
	) {
		return ocorrenciaService.resolver(empresaId(), id, new OcorrenciaResolucaoRequest(status, observacao), foto);
	}

	@GetMapping("/{id}/evidencia")
	public ResponseEntity<Resource> evidencia(@PathVariable Long id) {
		EvidenciaConteudo conteudo = ocorrenciaService.evidencia(empresaId(), id);
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(conteudo.contentType()))
			.header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"evidencia\"")
			.body(conteudo.recurso());
	}

	private Long empresaId() {
		return SegurancaContexto.empresaIdObrigatoria();
	}
}
