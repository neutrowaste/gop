package br.com.gop.services;

import org.springframework.core.io.Resource;

public record EvidenciaConteudo(String contentType, Resource recurso) {
}
