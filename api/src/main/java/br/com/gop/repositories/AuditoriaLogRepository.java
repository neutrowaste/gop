package br.com.gop.repositories;

import br.com.gop.models.AuditoriaLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AuditoriaLogRepository extends JpaRepository<AuditoriaLog, Long> {

	@Query("""
		select a
		from AuditoriaLog a
		left join fetch a.usuario
		where a.empresa.id = :empresaId
		  and a.entidade = :entidade
		  and a.entidadeId = :entidadeId
		order by a.ocorridoEm desc, a.id desc
		""")
	List<AuditoriaLog> findHistorico(
		@Param("empresaId") Long empresaId,
		@Param("entidade") String entidade,
		@Param("entidadeId") Long entidadeId
	);
}
