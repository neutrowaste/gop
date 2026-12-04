package br.com.gop.repositories;

import br.com.gop.models.EscalaPapeleiraServico;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EscalaPapeleiraServicoRepository extends JpaRepository<EscalaPapeleiraServico, Long> {

	List<EscalaPapeleiraServico> findByEmpresaIdAndEscalaIdOrderByIdAsc(Long empresaId, Long escalaId);

	void deleteByEmpresaIdAndEscalaId(Long empresaId, Long escalaId);
}
