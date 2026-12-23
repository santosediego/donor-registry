package com.santosediego.donorregistry.donor.repositories;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.santosediego.donorregistry.donor.dto.DonorExportDTO;
import com.santosediego.donorregistry.donor.dto.DonorSummaryDTO;
import com.santosediego.donorregistry.donor.entities.Donor;

@Repository
public interface DonorRepository extends JpaRepository<Donor, Long> {

	boolean existsByCpf(String cpf);

	boolean existsByCpfAndIdNot(String cpf, Long id);

	// Which of these CPFs are already registered (CSV import, one block at a time)
	@Query("SELECT d.cpf FROM Donor d WHERE d.cpf IN :cpfs")
	List<String> findExistingCpfs(@Param("cpfs") Collection<String> cpfs);

	/*
	 * LEFT JOIN (not INNER) so a donor without address still shows up, and a direct
	 * projection so no Address entity is loaded (no N+1). The filter and its
	 * parameters are in DonorSearchQueries.
	 */
	@Query(value = "SELECT new com.santosediego.donorregistry.donor.dto.DonorSummaryDTO("
			+ "d.id, d.name, d.phone, d.cpf, d.rg, d.bloodType, a.city) "
			+ "FROM Donor d LEFT JOIN d.address a" + DonorSearchQueries.WHERE,
			countQuery = "SELECT COUNT(d) FROM Donor d" + DonorSearchQueries.WHERE)
	Page<DonorSummaryDTO> search(@Param("filtered") boolean filtered, @Param("name") String name,
			@Param("cpfSearch") boolean cpfSearch, @Param("cpf") String cpf, @Param("rg") String rg,
			Pageable pageable);

	// One page of the CSV export, after the last id already written. Direct projection: no N+1
	@Query("SELECT new com.santosediego.donorregistry.donor.dto.DonorExportDTO("
			+ "d.id, d.name, d.cpf, d.rg, d.birthDate, d.gender, d.bloodType, d.weight, d.maritalStatus, d.phone, "
			+ "a.street, a.number, a.complement, a.neighborhood, a.zipCode, a.city, a.state) "
			+ "FROM Donor d LEFT JOIN d.address a WHERE d.id > :lastId ORDER BY d.id")
	List<DonorExportDTO> findExportPage(@Param("lastId") Long lastId, Limit limit);

	// The donors of a report with their addresses in ONE query (JOIN FETCH, so no N+1). The LEFT keeps
	// a donor without address. Same order as the donor list: name, then id
	@Query("SELECT d FROM Donor d LEFT JOIN FETCH d.address WHERE d.id IN :ids ORDER BY d.name, d.id")
	List<Donor> findAllForReport(@Param("ids") Collection<Long> ids);
}
