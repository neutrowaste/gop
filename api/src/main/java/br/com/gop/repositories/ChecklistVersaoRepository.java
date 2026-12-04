package br.com.gop.repositories;

import br.com.gop.models.ChecklistVersao;
import br.com.gop.models.StatusVersaoChecklist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChecklistVersaoRepository extends JpaRepository<ChecklistVersao, Long> {

	@Query("""
		select distinct v
		from ChecklistVersao v
		left join fetch v.itens
		where v.empresa.id = :empresaId
		  and v.modelo.id = :modeloId
		order by v.numeroVersao desc
		""")
	List<ChecklistVersao> findByEmpresaIdAndModeloIdComItens(
		@Param("empresaId") Long empresaId,
		@Param("modeloId") Long modeloId
	);

	@Query("""
		select v
		from ChecklistVersao v
		left join fetch v.itens
		where v.id = :id
		  and v.empresa.id = :empresaId
		""")
	Optional<ChecklistVersao> findByIdAndEmpresaIdComItens(
		@Param("id") Long id,
		@Param("empresaId") Long empresaId
	);

	Optional<ChecklistVersao> findTopByModeloIdOrderByNumeroVersaoDesc(Long modeloId);

	List<ChecklistVersao> findByModeloIdAndStatus(Long modeloId, StatusVersaoChecklist status);

	@Query("""
		select v
		from ChecklistVersao v
		join fetch v.modelo m
		where v.empresa.id = :empresaId
		  and v.status = br.com.gop.models.StatusVersaoChecklist.PUBLICADA
		  and m.ativo = true
		  and (:tipoServico is null or m.tipoServico = :tipoServico)
		order by m.nome asc, v.numeroVersao desc
		""")
	List<ChecklistVersao> findPublicadasPorEmpresaETipo(
		@Param("empresaId") Long empresaId,
		@Param("tipoServico") br.com.gop.models.TipoServicoPapeleira tipoServico
	);
}
