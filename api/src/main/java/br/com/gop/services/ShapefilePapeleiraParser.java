package br.com.gop.services;

import org.geotools.api.feature.simple.SimpleFeature;
import org.geotools.api.feature.simple.SimpleFeatureType;
import org.geotools.api.feature.type.AttributeDescriptor;
import org.geotools.api.feature.type.GeometryDescriptor;
import org.geotools.api.referencing.FactoryException;
import org.geotools.api.referencing.crs.CoordinateReferenceSystem;
import org.geotools.api.referencing.operation.MathTransform;
import org.geotools.api.referencing.operation.TransformException;
import org.geotools.data.shapefile.ShapefileDataStore;
import org.geotools.data.simple.SimpleFeatureIterator;
import org.geotools.geometry.jts.JTS;
import org.geotools.referencing.CRS;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.MultiPoint;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lê geometrias Point de um .shp (extraído de ZIP) e converte para WGS84 (SRID 4326).
 * Conforme PAP-001 §03A: exige SRC resolvível (.prj) e rejeita geometrias incompatíveis.
 */
public final class ShapefilePapeleiraParser {

	private static final Logger LOGGER = LoggerFactory.getLogger(ShapefilePapeleiraParser.class);
	private static final int SRID = 4326;
	private static final int MAX_FEATURES = 20_000;
	private static final GeometryFactory FACTORY = new GeometryFactory(new PrecisionModel(), SRID);

	private ShapefilePapeleiraParser() {
	}

	public static ShapefilePapeleiraFeature.Leitura ler(
		Path arquivoShp,
		ShapefilePapeleiraFeature.MapeamentoAtributos mapeamento,
		String charsetNome
	) {
		Charset charset = charsetDe(charsetNome);
		ShapefilePapeleiraFeature.MapeamentoAtributos mapa = mapeamento == null
			? ShapefilePapeleiraFeature.MapeamentoAtributos.padrao()
			: mapeamento;
		ShapefileDataStore store = null;
		try {
			store = new ShapefileDataStore(arquivoShp.toUri().toURL());
			store.setCharset(charset);
			SimpleFeatureType schema = store.getSchema();

			validarTipoGeometria(schema.getGeometryDescriptor());
			CoordinateReferenceSystem origem = schema.getCoordinateReferenceSystem();
			if (origem == null) {
				throw new RegraNegocioException(
					"Shapefile sem definição de SRC (.prj ausente ou desconhecido). Inclua o arquivo .prj válido."
				);
			}
			MathTransform paraWgs84 = transformParaWgs84(origem);
			String srcDetectado = rotuloSrc(origem);

			List<String> atributosDisponiveis = listarAtributosTexto(schema);
			String attrCodigo = resolverAtributo(schema, mapa.codigo(), "CODIGO", "CODE", "COD", "ID_PAP", "PAPELEIRA", "NUM", "ID");
			String attrQr = resolverAtributo(schema, mapa.qrCode(), "QR_CODE", "QRCODE", "QR", "TAG", "ETIQUETA");
			String attrEndereco = resolverAtributo(schema, mapa.endereco(), "ENDERECO", "LOGRADOURO", "RUA", "LOCAL", "END");
			String attrBairro = resolverAtributo(schema, mapa.bairro(), "BAIRRO");
			String attrLote = resolverAtributo(schema, mapa.lote(), "LOTE");
			String attrRpa = resolverAtributo(schema, mapa.rpa(), "RPA");
			String attrContrato = resolverAtributo(schema, mapa.codigoContrato(), "CONTRATO", "COD_CONTRATO", "CODIGO_CONTRATO");

			List<ShapefilePapeleiraFeature> features = new ArrayList<>();
			int indice = 0;
			try (SimpleFeatureIterator it = store.getFeatureSource().getFeatures().features()) {
				while (it.hasNext()) {
					if (features.size() >= MAX_FEATURES) {
						throw new RegraNegocioException("Shapefile excede " + MAX_FEATURES + " pontos");
					}
					SimpleFeature feature = it.next();
					indice++;
					Point ponto = null;
					String erroGeom = null;
					try {
						ponto = extrairPonto4326(feature.getDefaultGeometry(), paraWgs84);
						if (ponto == null) {
							erroGeom = "Geometria vazia ou incompatível (esperado Point)";
						}
					} catch (RegraNegocioException | TransformException exception) {
						erroGeom = exception.getMessage();
					}

					features.add(new ShapefilePapeleiraFeature(
						indice,
						texto(feature, attrCodigo),
						texto(feature, attrQr),
						texto(feature, attrEndereco),
						texto(feature, attrBairro),
						texto(feature, attrLote),
						texto(feature, attrRpa),
						texto(feature, attrContrato),
						ponto,
						erroGeom
					));
				}
			}

			if (features.isEmpty()) {
				throw new RegraNegocioException("O shapefile não contém registros de pontos");
			}

			LOGGER.info(
				"Shapefile de papeleiras lido: arquivo={}, src={}, features={}",
				arquivoShp.getFileName(),
				srcDetectado,
				features.size()
			);
			return new ShapefilePapeleiraFeature.Leitura(srcDetectado, atributosDisponiveis, features);
		} catch (RegraNegocioException exception) {
			throw exception;
		} catch (IOException | FactoryException exception) {
			throw new RegraNegocioException("Falha ao ler shapefile de pontos: " + exception.getMessage());
		} finally {
			if (store != null) {
				store.dispose();
			}
		}
	}

	private static void validarTipoGeometria(GeometryDescriptor descriptor) {
		if (descriptor == null || descriptor.getType() == null || descriptor.getType().getBinding() == null) {
			throw new RegraNegocioException("Shapefile sem coluna geométrica válida");
		}
		Class<?> binding = descriptor.getType().getBinding();
		if (!Point.class.isAssignableFrom(binding) && !MultiPoint.class.isAssignableFrom(binding)) {
			throw new RegraNegocioException(
				"Geometria incompatível (" + binding.getSimpleName() + "). Envie um shapefile de pontos (Point)."
			);
		}
	}

	private static Point extrairPonto4326(Object bruto, MathTransform paraWgs84) throws TransformException {
		if (!(bruto instanceof Geometry geometry) || geometry.isEmpty()) {
			return null;
		}
		Geometry copia = geometry.copy();
		if (paraWgs84 != null) {
			copia = JTS.transform(copia, paraWgs84);
		}
		Point origem;
		if (copia instanceof Point p) {
			origem = p;
		} else if (copia instanceof MultiPoint mp && mp.getNumGeometries() == 1 && mp.getGeometryN(0) instanceof Point p) {
			origem = p;
		} else {
			throw new RegraNegocioException("Geometria incompatível: esperado Point único");
		}
		double lon = origem.getX();
		double lat = origem.getY();
		GeometriaWkt.validarCoordenadas(lat, lon);
		Point resultado = FACTORY.createPoint(new Coordinate(lon, lat));
		resultado.setSRID(SRID);
		return resultado;
	}

	private static MathTransform transformParaWgs84(CoordinateReferenceSystem origem) throws FactoryException {
		CoordinateReferenceSystem wgs84 = CRS.decode("EPSG:4326", true);
		if (CRS.equalsIgnoreMetadata(origem, wgs84)) {
			return null;
		}
		return CRS.findMathTransform(origem, wgs84, true);
	}

	private static String rotuloSrc(CoordinateReferenceSystem crs) {
		try {
			Integer epsg = CRS.lookupEpsgCode(crs, false);
			if (epsg != null) {
				return "EPSG:" + epsg + " (" + crs.getName().getCode() + ")";
			}
		} catch (FactoryException ignored) {
			// usa nome textual do PRJ
		}
		return crs.getName() == null ? "Desconhecido" : crs.getName().getCode();
	}

	private static List<String> listarAtributosTexto(SimpleFeatureType schema) {
		List<String> nomes = new ArrayList<>();
		for (AttributeDescriptor attr : schema.getAttributeDescriptors()) {
			if (attr instanceof GeometryDescriptor) {
				continue;
			}
			nomes.add(attr.getLocalName());
		}
		return nomes;
	}

	private static String resolverAtributo(SimpleFeatureType schema, String preferido, String... fallbacks) {
		if (preferido != null && !preferido.isBlank()) {
			String exato = buscarNomeAtributo(schema, preferido.strip());
			if (exato != null) {
				return exato;
			}
			return null;
		}
		for (String candidato : fallbacks) {
			String encontrado = buscarNomeAtributo(schema, candidato);
			if (encontrado != null) {
				return encontrado;
			}
		}
		return null;
	}

	private static String buscarNomeAtributo(SimpleFeatureType schema, String nome) {
		for (AttributeDescriptor attr : schema.getAttributeDescriptors()) {
			if (attr instanceof GeometryDescriptor) {
				continue;
			}
			if (attr.getLocalName().equalsIgnoreCase(nome)) {
				return attr.getLocalName();
			}
		}
		return null;
	}

	private static String texto(SimpleFeature feature, String atributo) {
		if (atributo == null) {
			return null;
		}
		Object valor = feature.getAttribute(atributo);
		if (valor == null) {
			return null;
		}
		String texto = valor.toString().strip();
		return texto.isEmpty() ? null : texto;
	}

	private static Charset charsetDe(String nome) {
		if (nome == null || nome.isBlank()) {
			return StandardCharsets.UTF_8;
		}
		try {
			return Charset.forName(nome.strip());
		} catch (IllegalArgumentException exception) {
			throw new RegraNegocioException("Charset inválido: " + nome);
		}
	}
}
