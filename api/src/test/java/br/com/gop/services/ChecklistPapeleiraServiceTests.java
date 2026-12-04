package br.com.gop.services;

import br.com.gop.models.ChecklistItem;
import br.com.gop.models.ChecklistItemRequest;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChecklistPapeleiraServiceTests {

	private static final Long EMPRESA_ID = 1L;

	@Mock
	private EmpresaService empresaService;
	@Mock
	private PapeleiraService papeleiraService;
	@Mock
	private ChecklistModeloRepository modeloRepository;
	@Mock
	private ChecklistVersaoRepository versaoRepository;
	@Mock
	private AuditoriaService auditoriaService;

	private ChecklistPapeleiraService service;

	@BeforeEach
	void setup() {
		service = new ChecklistPapeleiraService(
			empresaService,
			papeleiraService,
			modeloRepository,
			versaoRepository,
			auditoriaService
		);
	}

	@Test
	void criaModeloComItensIlustrativosPap001EmRascunho() {
		Empresa empresa = empresa();
		when(empresaService.buscarEntidade(EMPRESA_ID)).thenReturn(empresa);
		when(modeloRepository.existsByEmpresaIdAndCodigoIgnoreCase(EMPRESA_ID, "CHK-HIG-01")).thenReturn(false);
		when(modeloRepository.save(any(ChecklistModelo.class))).thenAnswer(inv -> {
			ChecklistModelo m = inv.getArgument(0);
			m.setId(20L);
			return m;
		});
		when(versaoRepository.save(any(ChecklistVersao.class))).thenAnswer(inv -> {
			ChecklistVersao v = inv.getArgument(0);
			v.setId(200L);
			return v;
		});

		ChecklistModeloResponse criado = service.criarModelo(
			EMPRESA_ID,
			new ChecklistModeloRequest(
				"chk-hig-01",
				"Checklist Higienização e Vistoria",
				"Padrão inicial",
				TipoServicoPapeleira.HIGIENIZACAO,
				"CTR-01",
				true,
				true
			)
		);

		assertThat(criado.codigo()).isEqualTo("CHK-HIG-01");
		assertThat(criado.versoes()).hasSize(1);
		assertThat(criado.versoes().get(0).status()).isEqualTo(StatusVersaoChecklist.RASCUNHO);
		assertThat(criado.versoes().get(0).itens()).hasSize(2);
		assertThat(criado.versoes().get(0).itens().get(0).codigo()).isEqualTo("HIGIENIZACAO");
	}

	@Test
	void criaModeloDeVistoriaComQuatroItensPadraoDeInspecaoEDano() {
		Empresa empresa = empresa();
		when(empresaService.buscarEntidade(EMPRESA_ID)).thenReturn(empresa);
		when(modeloRepository.existsByEmpresaIdAndCodigoIgnoreCase(EMPRESA_ID, "CHK-VIST-01")).thenReturn(false);
		when(modeloRepository.save(any(ChecklistModelo.class))).thenAnswer(inv -> {
			ChecklistModelo m = inv.getArgument(0);
			m.setId(21L);
			return m;
		});
		when(versaoRepository.save(any(ChecklistVersao.class))).thenAnswer(inv -> {
			ChecklistVersao v = inv.getArgument(0);
			v.setId(201L);
			return v;
		});

		ChecklistModeloResponse criado = service.criarModelo(
			EMPRESA_ID,
			new ChecklistModeloRequest(
				"chk-vist-01",
				"Checklist Vistoria",
				"Inspeção física",
				TipoServicoPapeleira.VISTORIA,
				"CTR-01",
				true,
				true
			)
		);

		assertThat(criado.versoes().get(0).itens()).hasSize(4);
		assertThat(criado.versoes().get(0).itens()).anyMatch(i -> "REPARO_TROCA".equals(i.codigo()));
	}

	@Test
	void bloqueiaEdicaoDeVersaoPublicadaEClonaNovaVersaoPreservandoAnterior() {
		Empresa empresa = empresa();
		ChecklistModelo modelo = new ChecklistModelo();
		modelo.setId(20L);
		modelo.setEmpresa(empresa);
		modelo.setCodigo("CHK-01");
		modelo.setNome("Padrão");
		modelo.setTipoServico(TipoServicoPapeleira.HIGIENIZACAO);

		ChecklistVersao v1 = new ChecklistVersao();
		v1.setId(200L);
		v1.setEmpresa(empresa);
		v1.setModelo(modelo);
		v1.setNumeroVersao(1);
		v1.setStatus(StatusVersaoChecklist.PUBLICADA);
		ChecklistItem item1 = new ChecklistItem();
		item1.setId(1L);
		item1.setEmpresa(empresa);
		item1.setVersao(v1);
		item1.setOrdem(1);
		item1.setCodigo("HIGIENIZACAO");
		item1.setTitulo("Higienização realizada");
		item1.setTipoResposta(TipoRespostaChecklist.SIM_NAO_NA);
		item1.setExigenciaEvidencia(ExigenciaEvidenciaChecklist.QUANDO_SIM);
		v1.setItens(new ArrayList<>(List.of(item1)));

		when(empresaService.buscarEntidade(EMPRESA_ID)).thenReturn(empresa);
		when(versaoRepository.findByIdAndEmpresaIdComItens(200L, EMPRESA_ID)).thenReturn(Optional.of(v1));

		ChecklistVersaoRequest tentativaEdicao = new ChecklistVersaoRequest(
			LocalDate.of(2026, 12, 1),
			null,
			null,
			List.of(new ChecklistItemRequest(
				1, "OUTRO", "Tentativa", TipoRespostaChecklist.TEXTO, true, ExigenciaEvidenciaChecklist.NENHUMA, false, null
			))
		);

		assertThatThrownBy(() -> service.atualizarVersaoRascunho(EMPRESA_ID, 20L, 200L, tentativaEdicao))
			.isInstanceOf(RegraNegocioException.class)
			.hasMessageContaining("imutável");

		when(modeloRepository.findByIdAndEmpresaId(20L, EMPRESA_ID)).thenReturn(Optional.of(modelo));
		when(versaoRepository.findByEmpresaIdAndModeloIdComItens(EMPRESA_ID, 20L)).thenReturn(List.of(v1));
		when(versaoRepository.save(any(ChecklistVersao.class))).thenAnswer(inv -> {
			ChecklistVersao v = inv.getArgument(0);
			if (v.getId() == null) {
				v.setId(201L);
			}
			return v;
		});

		ChecklistVersaoResponse v2 = service.criarNovaVersao(EMPRESA_ID, 20L);
		assertThat(v2.numeroVersao()).isEqualTo(2);
		assertThat(v2.status()).isEqualTo(StatusVersaoChecklist.RASCUNHO);
		assertThat(v2.itens()).hasSize(1);
		assertThat(v1.getStatus()).isEqualTo(StatusVersaoChecklist.PUBLICADA);
		assertThat(v1.getItens()).hasSize(1);
	}

	@Test
	void publicarNovaVersaoArquivaVersaoPublicadaAnterior() {
		Empresa empresa = empresa();
		ChecklistModelo modelo = new ChecklistModelo();
		modelo.setId(20L);
		modelo.setEmpresa(empresa);

		ChecklistVersao v1 = new ChecklistVersao();
		v1.setId(200L);
		v1.setModelo(modelo);
		v1.setNumeroVersao(1);
		v1.setStatus(StatusVersaoChecklist.PUBLICADA);

		ChecklistVersao v2 = new ChecklistVersao();
		v2.setId(201L);
		v2.setModelo(modelo);
		v2.setNumeroVersao(2);
		v2.setStatus(StatusVersaoChecklist.RASCUNHO);
		ChecklistItem item = new ChecklistItem();
		item.setOrdem(1);
		item.setCodigo("HIG");
		item.setTitulo("Higienização");
		item.setTipoResposta(TipoRespostaChecklist.SIM_NAO_NA);
		item.setExigenciaEvidencia(ExigenciaEvidenciaChecklist.QUANDO_SIM);
		v2.setItens(new ArrayList<>(List.of(item)));

		when(empresaService.buscarEntidade(EMPRESA_ID)).thenReturn(empresa);
		when(versaoRepository.findByIdAndEmpresaIdComItens(201L, EMPRESA_ID)).thenReturn(Optional.of(v2));
		when(versaoRepository.findByModeloIdAndStatus(20L, StatusVersaoChecklist.PUBLICADA)).thenReturn(List.of(v1));
		when(versaoRepository.save(any(ChecklistVersao.class))).thenAnswer(inv -> inv.getArgument(0));

		ChecklistVersaoResponse publicada = service.publicarVersao(EMPRESA_ID, 20L, 201L, 99L);

		assertThat(publicada.status()).isEqualTo(StatusVersaoChecklist.PUBLICADA);
		assertThat(publicada.publicadaPorUsuarioId()).isEqualTo(99L);
		assertThat(v1.getStatus()).isEqualTo(StatusVersaoChecklist.ARQUIVADA);
	}

	private static Empresa empresa() {
		Empresa e = new Empresa();
		e.setId(EMPRESA_ID);
		e.setAtivo(true);
		return e;
	}
}
