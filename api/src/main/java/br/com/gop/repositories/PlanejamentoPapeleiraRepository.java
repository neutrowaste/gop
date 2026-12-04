package br.com.gop.repositories;

import br.com.gop.models.PlanejamentoPapeleira;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface PlanejamentoPapeleiraRepository
	extends JpaRepository<PlanejamentoPapeleira, Long>, JpaSpecificationExecutor<PlanejamentoPapeleira> {

	Optional<PlanejamentoPapeleira> findByIdAndEmpresaId(Long id, Long empresaId);

	Optional<PlanejamentoPapeleira> findFirstByEmpresaIdAndEscalaIdOrderByIdDesc(Long empresaId, Long escalaId);
}
