package br.com.gop.services;

import org.geotools.api.data.FeatureWriter;
import org.geotools.api.data.Transaction;
import org.geotools.api.feature.simple.SimpleFeature;
import org.geotools.api.feature.simple.SimpleFeatureType;
import org.geotools.api.referencing.crs.CoordinateReferenceSystem;
import org.geotools.data.shapefile.ShapefileDataStore;
import org.geotools.data.shapefile.ShapefileDataStoreFactory;
import org.geotools.feature.simple.SimpleFeatureTypeBuilder;
import org.geotools.referencing.CRS;
import org.geotools.referencing.crs.DefaultGeographicCRS;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.data.Offset.offset;

class ShapefilePapeleiraParserTests {

	private static final GeometryFactory FACTORY = new GeometryFactory();

	@TempDir
	Path temp;

	@Test
	void lePontosEmSirgas2000Utm25SConvertoParaWgs84() throws Exception {
		CoordinateReferenceSystem sirgasUtm25s = CRS.decode("EPSG:31985", true);
		// Recife (~ -34.881, -8.047) em UTM fuso 25S SIRGAS 2000: E≈292694, N≈9110095
		Point pontoUtm = FACTORY.createPoint(new Coordinate(292694.0, 9110095.0));
		Path shp = escreverShapefilePontos(temp.resolve("utm.shp"), sirgasUtm25s, pontoUtm, "PAP-0700", "QR-0700");

		ShapefilePapeleiraFeature.Leitura leitura = ShapefilePapeleiraParser.ler(
			shp,
			ShapefilePapeleiraFeature.MapeamentoAtributos.padrao(),
			"UTF-8"
		);

		assertThat(leitura.features()).hasSize(1);
		assertThat(leitura.atributosDisponiveis()).contains("CODIGO", "QR_CODE", "ENDERECO");
		ShapefilePapeleiraFeature item = leitura.features().get(0);
		assertThat(item.erroGeometria()).isNull();
		assertThat(item.codigo()).isEqualTo("PAP-0700");
		assertThat(item.qrCode()).isEqualTo("QR-0700");
		assertThat(item.geom().getSRID()).isEqualTo(4326);
		assertThat(item.geom().getX()).isCloseTo(-34.881, offset(0.02));
		assertThat(item.geom().getY()).isCloseTo(-8.047, offset(0.02));
	}

	@Test
	void rejeitaShapefileSemPrj() throws Exception {
		Point ponto = FACTORY.createPoint(new Coordinate(-34.881, -8.047));
		Path shp = escreverShapefilePontos(temp.resolve("sem_prj.shp"), DefaultGeographicCRS.WGS84, ponto, "PAP-01", null);
		Files.deleteIfExists(temp.resolve("sem_prj.prj"));

		assertThatThrownBy(() -> ShapefilePapeleiraParser.ler(
			shp,
			ShapefilePapeleiraFeature.MapeamentoAtributos.padrao(),
			"UTF-8"
		))
			.isInstanceOf(RegraNegocioException.class)
			.hasMessageContaining(".prj");
	}

	@Test
	void rejeitaGeometriaIncompativelLineString() throws Exception {
		Path shp = temp.resolve("linhas.shp");
		SimpleFeatureTypeBuilder builder = new SimpleFeatureTypeBuilder();
		builder.setName("linhas");
		builder.setCRS(DefaultGeographicCRS.WGS84);
		builder.add("the_geom", LineString.class);
		builder.length(40).add("CODIGO", String.class);
		SimpleFeatureType schema = builder.buildFeatureType();

		ShapefileDataStore store = (ShapefileDataStore) new ShapefileDataStoreFactory()
			.createNewDataStore(Map.of("url", shp.toUri().toURL()));
		store.createSchema(schema);
		try (FeatureWriter<SimpleFeatureType, SimpleFeature> writer =
				store.getFeatureWriterAppend(store.getTypeNames()[0], Transaction.AUTO_COMMIT)) {
			SimpleFeature feature = writer.next();
			feature.setAttribute("the_geom", FACTORY.createLineString(new Coordinate[] {
				new Coordinate(-34.881, -8.047),
				new Coordinate(-34.882, -8.048)
			}));
			feature.setAttribute("CODIGO", "TR-1");
			writer.write();
		} finally {
			store.dispose();
		}

		assertThatThrownBy(() -> ShapefilePapeleiraParser.ler(
			shp,
			ShapefilePapeleiraFeature.MapeamentoAtributos.padrao(),
			"UTF-8"
		))
			.isInstanceOf(RegraNegocioException.class)
			.hasMessageContaining("Geometria incompatível");
	}

	private static Path escreverShapefilePontos(
		Path shp,
		CoordinateReferenceSystem crs,
		Point ponto,
		String codigo,
		String qr
	) throws Exception {
		Files.createDirectories(shp.getParent());
		SimpleFeatureTypeBuilder builder = new SimpleFeatureTypeBuilder();
		builder.setName("papeleiras");
		builder.setCRS(crs);
		builder.add("the_geom", Point.class);
		builder.length(40).add("CODIGO", String.class);
		builder.length(60).add("QR_CODE", String.class);
		builder.length(100).add("ENDERECO", String.class);
		SimpleFeatureType schema = builder.buildFeatureType();

		ShapefileDataStore store = (ShapefileDataStore) new ShapefileDataStoreFactory()
			.createNewDataStore(Map.of("url", shp.toUri().toURL()));
		store.createSchema(schema);
		try (FeatureWriter<SimpleFeatureType, SimpleFeature> writer =
				store.getFeatureWriterAppend(store.getTypeNames()[0], Transaction.AUTO_COMMIT)) {
			SimpleFeature feature = writer.next();
			feature.setAttribute("the_geom", ponto);
			feature.setAttribute("CODIGO", codigo);
			feature.setAttribute("QR_CODE", qr);
			feature.setAttribute("ENDERECO", "Av. Boa Viagem, 100");
			writer.write();
		} finally {
			store.dispose();
		}
		return shp;
	}
}
