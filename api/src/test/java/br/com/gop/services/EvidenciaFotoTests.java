package br.com.gop.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EvidenciaFotoTests {

	@TempDir
	Path diretorio;

	@Test
	void reconheceJpegPngEWebpPelosBytes() {
		assertThat(EvidenciaFoto.identificar(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}).contentType())
			.isEqualTo("image/jpeg");
		assertThat(EvidenciaFoto.identificar(new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0, 0, 0, 0}).extensao())
			.isEqualTo("png");
		byte[] webp = new byte[12];
		webp[0] = 'R';
		webp[1] = 'I';
		webp[2] = 'F';
		webp[3] = 'F';
		webp[8] = 'W';
		webp[9] = 'E';
		webp[10] = 'B';
		webp[11] = 'P';
		assertThat(EvidenciaFoto.identificar(webp).contentType()).isEqualTo("image/webp");
	}

	@Test
	void recusaArquivoQueNaoEFoto() {
		assertThatThrownBy(() -> EvidenciaFoto.identificar("texto".getBytes()))
			.isInstanceOf(RegraNegocioException.class)
			.hasMessage("A foto deve ser JPEG, PNG ou WebP");
	}

	@Test
	void gravaNoDiretorioDaEmpresaERecusaCaminhoForaDaRaiz() throws Exception {
		EvidenciaArquivoService service = new EvidenciaArquivoService(diretorio.toString());
		byte[] jpeg = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};

		EvidenciaArquivoService.Gravacao gravacao = service.gravar(7L, 9L, jpeg);

		assertThat(gravacao.caminhoRelativo()).isEqualTo("7/9.jpg");
		assertThat(gravacao.contentType()).isEqualTo("image/jpeg");
		assertThat(Files.readAllBytes(diretorio.resolve("7/9.jpg"))).containsExactly(jpeg);
		assertThat(service.abrir(gravacao.caminhoRelativo()).contentLength()).isEqualTo(jpeg.length);
		assertThatThrownBy(() -> service.abrir("../segredo.txt"))
			.isInstanceOf(RecursoNaoEncontradoException.class);
	}
}
