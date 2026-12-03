package br.com.gop.services;

import br.com.gop.models.Empresa;
import br.com.gop.models.Modulo;
import br.com.gop.models.Papeleira;
import br.com.gop.models.PapeleiraImportacaoConfirmarRequest;
import br.com.gop.models.PapeleiraImportacaoPreviewResponse;
import br.com.gop.models.PapeleiraImportacaoResultadoResponse;
import br.com.gop.models.PapeleiraRequest;
import br.com.gop.models.PapeleiraResponse;
import br.com.gop.models.Setor;
import br.com.gop.repositories.AuditoriaLogRepository;
import br.com.gop.repositories.EmpresaModuloRepository;
import br.com.gop.repositories.PapeleiraRepository;
import org.geotools.api.data.FeatureWriter;
import org.geotools.api.data.Transaction;
import org.geotools.api.feature.simple.SimpleFeature;
import org.geotools.api.feature.simple.SimpleFeatureType;
import org.geotools.data.shapefile.ShapefileDataStore;
import org.geotools.data.shapefile.ShapefileDataStoreFactory;
import org.geotools.feature.simple.SimpleFeatureTypeBuilder;
import org.geotools.referencing.crs.DefaultGeographicCRS;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PapeleiraServiceTests {

	private static final Long EMPRESA_ID = 1L;
	private static final Long SETOR_ID = 10L;

	@Mock
	private EmpresaService empresaService;
	@Mock
	private SetorService setorService;
	@Mock
	private EmpresaModuloRepository empresaModuloRepository;
	@Mock
	private PapeleiraRepository papeleiraRepository;
	@Mock
	private AuditoriaService auditoriaService;
	@Mock
	private AuditoriaLogRepository auditoriaLogRepository;

	private PapeleiraService service;

	@TempDir
	Path temp;

	@BeforeEach
	void setup() {
		service = new PapeleiraService(
			empresaService,
			setorService,
			empresaModuloRepository,
			papeleiraRepository,
			auditoriaService,
			auditoriaLogRepository
		);
	}

	@Test
	void bloqueiaQuandoEmpresaNaoPossuiModuloHabilitado() {
		when(empresaModuloRepository.existsModuloHabilitado(EMPRESA_ID, PapeleiraService.CODIGO_MODULO))
			.thenReturn(false);

		assertThatThrownBy(() -> service.buscar(EMPRESA_ID, 99L))
			.isInstanceOf(AccessDeniedException.class)
			.hasMessageContaining("Papeleiras");
	}

	@Test
	void rejeitaSetorDeOutroServico() {
		habilitarModulo();
		when(empresaService.buscarEntidade(EMPRESA_ID)).thenReturn(empresa());
		Setor setorVarricao = setor(SETOR_ID, "VARRIACAO_VIAS", null);
		when(setorService.buscarEntidade(EMPRESA_ID, SETOR_ID)).thenReturn(setorVarricao);

		PapeleiraRequest request = new PapeleiraRequest(
			SETOR_ID, "PAP-0700", "QR-0700", -8.047, -34.881, null,
			"Av. Boa Viagem", "Boa Viagem", "01", "RPA 01", "CTR-01",
			null, null, true, null
		);

		assertThatThrownBy(() -> service.criar(EMPRESA_ID, request))
			.isInstanceOf(RegraNegocioException.class)
			.hasMessageContaining("Coleta de Papeleiras");
	}

	@Test
	void criaPapeleiraManualESinalizaQuandoForaDoPoligonoDoSetor() {
		habilitarModulo();
		Empresa empresa = empresa();
		// Polígono pequeno em torno de (-34.88, -8.04)
		Setor setor = setor(
			SETOR_ID,
			PapeleiraService.CODIGO_MODULO,
			"POLYGON((-34.89 -8.05, -34.87 -8.05, -34.87 -8.03, -34.89 -8.03, -34.89 -8.05))"
		);
		when(empresaService.buscarEntidade(EMPRESA_ID)).thenReturn(empresa);
		when(setorService.buscarEntidade(EMPRESA_ID, SETOR_ID)).thenReturn(setor);
		when(papeleiraRepository.existsByEmpresaIdAndCodigoIgnoreCase(EMPRESA_ID, "PAP-0702")).thenReturn(false);
		when(papeleiraRepository.existsByEmpresaIdAndQrCodeIgnoreCase(EMPRESA_ID, "QR-0702")).thenReturn(false);
		when(papeleiraRepository.save(any(Papeleira.class))).thenAnswer(inv -> {
			Papeleira p = inv.getArgument(0);
			p.setId(702L);
			return p;
		});

		// Ponto fora do polígono
		PapeleiraRequest request = new PapeleiraRequest(
			SETOR_ID, "pap-0702", "QR-0702", -8.120, -34.950, null,
			"Rua Fora", "Imbiribeira", "01", "RPA 06", "CTR-01",
			null, "Instalada em esquina", true, null
		);

		PapeleiraResponse criada = service.criar(EMPRESA_ID, request);

		assertThat(criada.id()).isEqualTo(702L);
		assertThat(criada.codigo()).isEqualTo("PAP-0702");
		assertThat(criada.foraDoSetor()).isTrue();
		assertThat(criada.ativo()).isTrue();
		verify(auditoriaService).registrar(eq(empresa), eq("PAPELEIRA_CRIADA"), eq("Papeleira"), eq(702L), any());
	}

	@Test
	void atualizaPapeleiraRegistraAntesEDepoisNaAuditoria() {
		habilitarModulo();
		Empresa empresa = empresa();
		Setor setor = setor(SETOR_ID, PapeleiraService.CODIGO_MODULO, null);
		Papeleira existente = papeleira(50L, empresa, setor, "PAP-0700", "QR-ANTIGO", -8.047, -34.881);

		when(empresaService.buscarEntidade(EMPRESA_ID)).thenReturn(empresa);
		when(papeleiraRepository.findByIdAndEmpresaId(50L, EMPRESA_ID)).thenReturn(Optional.of(existente));
		when(setorService.buscarEntidade(EMPRESA_ID, SETOR_ID)).thenReturn(setor);
		when(papeleiraRepository.existsByEmpresaIdAndCodigoIgnoreCaseAndIdNot(EMPRESA_ID, "PAP-0700", 50L))
			.thenReturn(false);
		when(papeleiraRepository.existsByEmpresaIdAndQrCodeIgnoreCaseAndIdNot(EMPRESA_ID, "QR-NOVO", 50L))
			.thenReturn(false);
		when(papeleiraRepository.save(any(Papeleira.class))).thenAnswer(inv -> inv.getArgument(0));

		PapeleiraRequest request = new PapeleiraRequest(
			SETOR_ID, "PAP-0700", "QR-NOVO", -8.048, -34.882, null,
			"Novo endereço", "Centro", "01", "RPA 01", "CTR-01",
			null, null, true, null
		);

		PapeleiraResponse atualizada = service.atualizar(EMPRESA_ID, 50L, request);

		assertThat(atualizada.qrCode()).isEqualTo("QR-NOVO");
		@SuppressWarnings("unchecked")
		ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
		verify(auditoriaService).registrar(eq(empresa), eq("PAPELEIRA_ATUALIZADA"), eq("Papeleira"), eq(50L), captor.capture());
		assertThat(captor.getValue())
			.containsEntry("qrCodeAnterior", "QR-ANTIGO")
			.containsEntry("qrCode", "QR-NOVO")
			.containsEntry("latitudeAnterior", -8.047)
			.containsEntry("latitude", -8.048);
	}

	@Test
	void inativaPapeleiraSemExcluirPreservandoMotivo() {
		habilitarModulo();
		Empresa empresa = empresa();
		Setor setor = setor(SETOR_ID, PapeleiraService.CODIGO_MODULO, null);
		Papeleira existente = papeleira(51L, empresa, setor, "PAP-0701", "QR-0701", -8.047, -34.881);

		when(empresaService.buscarEntidade(EMPRESA_ID)).thenReturn(empresa);
		when(papeleiraRepository.findByIdAndEmpresaId(51L, EMPRESA_ID)).thenReturn(Optional.of(existente));
		when(papeleiraRepository.save(any(Papeleira.class))).thenAnswer(inv -> inv.getArgument(0));

		PapeleiraResponse inativada = service.inativar(EMPRESA_ID, 51L, "Removida por obra municipal");

		assertThat(inativada.ativo()).isFalse();
		assertThat(inativada.motivoInativacao()).isEqualTo("Removida por obra municipal");
		assertThat(inativada.inativadaEm()).isNotNull();
		verify(auditoriaService).registrar(eq(empresa), eq("PAPELEIRA_INATIVADA"), eq("Papeleira"), eq(51L), any());
	}

	@Test
	void previewEConfirmacaoDeImportacaoNaoSobrescreveSemAutorizacao() throws Exception {
		habilitarModulo();
		Empresa empresa = empresa();
		Setor setor = setor(SETOR_ID, PapeleiraService.CODIGO_MODULO, null);
		Papeleira jaExistente = papeleira(100L, empresa, setor, "PAP-0700", "QR-0700", -8.047, -34.881);

		when(empresaService.buscarEntidade(EMPRESA_ID)).thenReturn(empresa);
		when(setorService.buscarEntidade(EMPRESA_ID, SETOR_ID)).thenReturn(setor);
		when(papeleiraRepository.findByEmpresaIdOrderByCodigoAsc(EMPRESA_ID)).thenReturn(List.of(jaExistente));
		when(papeleiraRepository.save(any(Papeleira.class))).thenAnswer(inv -> {
			Papeleira p = inv.getArgument(0);
			if (p.getId() == null) {
				p.setId(101L);
			}
			return p;
		});

		MockMultipartFile zip = gerarZipShapefile(List.of(
			new String[] {"PAP-0700", "QR-0700", "-34.881", "-8.047"},
			new String[] {"PAP-0701", "QR-0701", "-34.882", "-8.048"}
		));

		PapeleiraImportacaoPreviewResponse preview = service.preVisualizarImportacao(
			EMPRESA_ID, SETOR_ID, zip, ShapefilePapeleiraFeature.MapeamentoAtributos.padrao(), "UTF-8"
		);

		assertThat(preview.lidos()).isEqualTo(2);
		assertThat(preview.validos()).isEqualTo(1);
		assertThat(preview.atualizaveis()).isEqualTo(1);
		assertThat(preview.duplicados()).isEqualTo(0);

		PapeleiraImportacaoConfirmarRequest confirmarSemSobrescrever = new PapeleiraImportacaoConfirmarRequest(
			SETOR_ID,
			false,
			List.of(
				new PapeleiraImportacaoConfirmarRequest.Item(
					1, "PAP-0700", "QR-0700", -8.047, -34.881, null, null, null, null, null, null
				),
				new PapeleiraImportacaoConfirmarRequest.Item(
					2, "PAP-0701", "QR-0701", -8.048, -34.882, null, null, null, null, null, null
				)
			)
		);

		PapeleiraImportacaoResultadoResponse resultado = service.confirmarImportacao(EMPRESA_ID, confirmarSemSobrescrever);
		assertThat(resultado.incluidos()).isEqualTo(1);
		assertThat(resultado.atualizados()).isEqualTo(0);
		assertThat(resultado.rejeitados()).isEqualTo(1);
		assertThat(resultado.itens().get(0).status()).isEqualTo("REJEITADO");
		assertThat(resultado.itens().get(1).status()).isEqualTo("INCLUIDO");
	}

	private void habilitarModulo() {
		when(empresaModuloRepository.existsModuloHabilitado(EMPRESA_ID, PapeleiraService.CODIGO_MODULO))
			.thenReturn(true);
	}

	private static Empresa empresa() {
		Empresa e = new Empresa();
		e.setId(EMPRESA_ID);
		e.setNome("Vital Recife");
		e.setAtivo(true);
		return e;
	}

	private static Setor setor(Long id, String codigoModulo, String polygonWkt) {
		Modulo modulo = new Modulo();
		modulo.setId(3L);
		modulo.setCodigo(codigoModulo);
		modulo.setNome(codigoModulo);
		modulo.setAtivo(true);

		Setor s = new Setor();
		s.setId(id);
		s.setCodigo("A007");
		s.setNome("Setor A007");
		s.setModulo(modulo);
		s.setAtivo(true);
		if (polygonWkt != null) {
			s.setGeom(GeometriaWkt.multiPolygonDeWkt(polygonWkt));
		}
		return s;
	}

	private static Papeleira papeleira(
		Long id,
		Empresa empresa,
		Setor setor,
		String codigo,
		String qr,
		double lat,
		double lng
	) {
		Papeleira p = new Papeleira();
		p.setId(id);
		p.setEmpresa(empresa);
		p.setSetor(setor);
		p.setCodigo(codigo);
		p.setQrCode(qr);
		p.setGeom(GeometriaWkt.pontoDe(lat, lng));
		p.setAtivo(true);
		return p;
	}

	private MockMultipartFile gerarZipShapefile(List<String[]> registros) throws Exception {
		Path shp = temp.resolve("lote.shp");
		SimpleFeatureTypeBuilder builder = new SimpleFeatureTypeBuilder();
		builder.setName("lote");
		builder.setCRS(DefaultGeographicCRS.WGS84);
		builder.add("the_geom", Point.class);
		builder.length(40).add("CODIGO", String.class);
		builder.length(60).add("QR_CODE", String.class);
		SimpleFeatureType schema = builder.buildFeatureType();

		GeometryFactory factory = new GeometryFactory();
		ShapefileDataStore store = (ShapefileDataStore) new ShapefileDataStoreFactory()
			.createNewDataStore(Map.of("url", shp.toUri().toURL()));
		store.createSchema(schema);
		try (FeatureWriter<SimpleFeatureType, SimpleFeature> writer =
				store.getFeatureWriterAppend(store.getTypeNames()[0], Transaction.AUTO_COMMIT)) {
			for (String[] reg : registros) {
				SimpleFeature feature = writer.next();
				feature.setAttribute("the_geom", factory.createPoint(
					new Coordinate(Double.parseDouble(reg[2]), Double.parseDouble(reg[3]))
				));
				feature.setAttribute("CODIGO", reg[0]);
				feature.setAttribute("QR_CODE", reg[1]);
				writer.write();
			}
		} finally {
			store.dispose();
		}

		ByteArrayOutputStream zip = new ByteArrayOutputStream();
		try (ZipOutputStream zos = new ZipOutputStream(zip)) {
			for (String ext : List.of(".shp", ".shx", ".dbf", ".prj")) {
				Path arquivo = Path.of(shp.toString().replace(".shp", ext));
				if (Files.exists(arquivo)) {
					zos.putNextEntry(new ZipEntry("lote" + ext));
					Files.copy(arquivo, zos);
					zos.closeEntry();
				}
			}
		}
		return new MockMultipartFile("arquivo", "lote.zip", "application/zip", zip.toByteArray());
	}
}
