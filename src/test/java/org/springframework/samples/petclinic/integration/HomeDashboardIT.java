package org.springframework.samples.petclinic.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.samples.petclinic.owner.PetTypeCount;
import org.springframework.samples.petclinic.owner.RecentVisit;
import org.springframework.samples.petclinic.vet.VetRepository;

/**
 * Home page dashboard against MySQL: the JPQL count and "latest visits" queries are
 * checked against plain SQL on the same database, then on the rendered page.
 * <p>
 * The container is shared with the other {@code *IT} classes, which add owners, pets and
 * visits in no fixed order. So the queries are compared with SQL run at the same moment,
 * and the seeded {@code db/mysql/data.sql} (10 owners, 13 pets, 4 visits, 6 vets) gives
 * lower bounds, or exact values where no test writes (vets).
 */
class HomeDashboardIT extends AbstractMySqlIT {

	@Autowired
	private VetRepository vets;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	@DisplayName("Home page counts match the database and include the seeded data")
	void countsMatchTheDatabase() {
		assertThat(this.owners.count()).isEqualTo(sqlCount("owners")).isGreaterThanOrEqualTo(10);
		assertThat(this.owners.countPets()).isEqualTo(sqlCount("pets")).isGreaterThanOrEqualTo(13);
		assertThat(this.owners.countVisits()).isEqualTo(sqlCount("visits")).isGreaterThanOrEqualTo(4);
		assertThat(this.vets.count()).isEqualTo(6);
	}

	@Test
	@DisplayName("Patients by type match a GROUP BY on MySQL, most common type first")
	void petsByTypeMatchTheDatabase() {
		List<PetTypeCount> expected = this.jdbc.query("""
				SELECT t.name, COUNT(p.id) FROM pets p JOIN types t ON t.id = p.type_id
				GROUP BY t.name ORDER BY COUNT(p.id) DESC, t.name""",
				(rs, row) -> new PetTypeCount(rs.getString(1), rs.getLong(2)));

		assertThat(this.owners.countPetsByType()).isEqualTo(expected);
		assertThat(expected).extracting(PetTypeCount::type)
			.contains("cat", "dog", "bird", "hamster", "lizard", "snake");
	}

	@Test
	@DisplayName("Latest visits are the 5 most recent rows on MySQL, newest first")
	void recentVisitsMatchTheDatabase() {
		List<Integer> expectedPetIds = this.jdbc
			.queryForList("SELECT pet_id FROM visits ORDER BY visit_date DESC, id DESC LIMIT 5", Integer.class);
		List<String> expectedPetNames = expectedPetIds.stream()
			.map(id -> this.jdbc.queryForObject("SELECT name FROM pets WHERE id = ?", String.class, id))
			.toList();

		List<RecentVisit> recent = this.owners.findRecentVisits(PageRequest.of(0, 5));

		assertThat(recent).hasSize(expectedPetIds.size()).isNotEmpty();
		assertThat(recent).extracting(RecentVisit::petName).containsExactlyElementsOf(expectedPetNames);
		assertThat(recent).extracting(RecentVisit::date).isSortedAccordingTo((a, b) -> b.compareTo(a));
		assertThat(recent).allSatisfy(visit -> {
			assertThat(visit.ownerId()).isNotNull();
			assertThat(visit.ownerLastName()).isNotBlank();
			assertThat(visit.petType()).isNotBlank();
		});

		ResponseEntity<String> page = get("/");
		assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(page.getBody()).contains(expectedPetNames.toArray(String[]::new))
			.contains("/owners/" + recent.get(0).ownerId());
	}

	private long sqlCount(String table) {
		Long count = this.jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
		return count == null ? 0 : count;
	}

}
