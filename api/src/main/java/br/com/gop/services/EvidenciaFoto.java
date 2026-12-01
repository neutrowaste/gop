package br.com.gop.services;

/**
 * Foto opcional da resolução de ocorrência. O tipo é lido dos bytes,
 * não do nome enviado pelo aparelho.
 */
public final class EvidenciaFoto {

	public static final int TAMANHO_MAXIMO = 8 * 1024 * 1024;

	private EvidenciaFoto() {
	}

	public record Formato(String contentType, String extensao) {
	}

	public static Formato identificar(byte[] bytes) {
		if (bytes == null || bytes.length == 0) {
			throw new RegraNegocioException("A foto está vazia");
		}
		if (bytes.length > TAMANHO_MAXIMO) {
			throw new RegraNegocioException("A foto deve ter no máximo 8 MB");
		}
		if (ehJpeg(bytes)) {
			return new Formato("image/jpeg", "jpg");
		}
		if (ehPng(bytes)) {
			return new Formato("image/png", "png");
		}
		if (ehWebp(bytes)) {
			return new Formato("image/webp", "webp");
		}
		throw new RegraNegocioException("A foto deve ser JPEG, PNG ou WebP");
	}

	private static boolean ehJpeg(byte[] bytes) {
		return bytes.length >= 3
			&& (bytes[0] & 0xFF) == 0xFF
			&& (bytes[1] & 0xFF) == 0xD8
			&& (bytes[2] & 0xFF) == 0xFF;
	}

	private static boolean ehPng(byte[] bytes) {
		return bytes.length >= 8
			&& (bytes[0] & 0xFF) == 0x89
			&& bytes[1] == 0x50
			&& bytes[2] == 0x4E
			&& bytes[3] == 0x47;
	}

	private static boolean ehWebp(byte[] bytes) {
		return bytes.length >= 12
			&& bytes[0] == 'R'
			&& bytes[1] == 'I'
			&& bytes[2] == 'F'
			&& bytes[3] == 'F'
			&& bytes[8] == 'W'
			&& bytes[9] == 'E'
			&& bytes[10] == 'B'
			&& bytes[11] == 'P';
	}
}
