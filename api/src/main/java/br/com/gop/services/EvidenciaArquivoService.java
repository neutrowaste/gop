package br.com.gop.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Guarda a foto da ocorrência no disco, separada por empresa.
 * O nome do arquivo vem do identificador, nunca do nome enviado pelo aparelho.
 */
@Service
public class EvidenciaArquivoService {

	private final Path raiz;

	public EvidenciaArquivoService(@Value("${gop.evidencias.diretorio:data/evidencias}") String diretorio) {
		this.raiz = Path.of(diretorio).toAbsolutePath().normalize();
	}

	public Gravacao gravar(Long empresaId, Long ocorrenciaId, byte[] bytes) {
		EvidenciaFoto.Formato formato = EvidenciaFoto.identificar(bytes);
		String relativo = empresaId + "/" + ocorrenciaId + "." + formato.extensao();
		Path destino = resolver(relativo);
		try {
			Files.createDirectories(destino.getParent());
			Files.write(destino, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
		} catch (IOException exception) {
			throw new UncheckedIOException("Não foi possível guardar a foto", exception);
		}
		return new Gravacao(relativo, formato.contentType());
	}

	public Resource abrir(String relativo) {
		Path destino = resolver(relativo);
		if (!Files.isRegularFile(destino)) {
			throw new RecursoNaoEncontradoException("Evidência não encontrada");
		}
		return new FileSystemResource(destino);
	}

	public void apagar(String relativo) {
		if (relativo == null || relativo.isBlank()) {
			return;
		}
		try {
			Files.deleteIfExists(resolver(relativo));
		} catch (IOException exception) {
			throw new UncheckedIOException("Não foi possível remover a foto", exception);
		}
	}

	private Path resolver(String relativo) {
		if (relativo == null || relativo.isBlank() || Path.of(relativo).isAbsolute()) {
			throw new RecursoNaoEncontradoException("Evidência não encontrada");
		}
		Path destino = raiz.resolve(relativo).normalize();
		if (!destino.startsWith(raiz)) {
			throw new RecursoNaoEncontradoException("Evidência não encontrada");
		}
		return destino;
	}

	public record Gravacao(String caminhoRelativo, String contentType) {
	}
}
