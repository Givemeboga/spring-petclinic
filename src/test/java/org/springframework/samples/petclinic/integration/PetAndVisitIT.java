package org.springframework.samples.petclinic.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.samples.petclinic.owner.Owner;
import org.springframework.samples.petclinic.owner.Pet;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/**
 * End-to-end scenarios around pets and visits, on an owner created by the test itself.
 */
class PetAndVisitIT extends AbstractMySqlIT {

	@Test
	@DisplayName("Add a pet to an owner → persisted in MySQL → visible on the owner page")
	void addedPetIsVisibleOnOwnerPage() {
		int ownerId = createOwner(uniqueLastName());

		ResponseEntity<String> response = postForm("/owners/" + ownerId + "/pets/new",
				petForm("Simba", LocalDate.now().minusYears(3), "cat"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
		Owner owner = this.owners.findById(ownerId).orElseThrow();
		Pet simba = owner.getPet("Simba");
		assertThat(simba).isNotNull();
		assertThat(simba.getType().getName()).isEqualTo("cat");
		assertThat(get("/owners/" + ownerId).getBody()).contains("Simba");
	}

	@Test
	@DisplayName("Book a visit for a pet → persisted in MySQL → visible on the owner page")
	void bookedVisitIsVisibleOnOwnerPage() {
		int ownerId = createOwner(uniqueLastName());
		postForm("/owners/" + ownerId + "/pets/new", petForm("Rex", LocalDate.now().minusYears(5), "dog"));
		int petId = this.owners.findById(ownerId).orElseThrow().getPet("Rex").getId();
		LocalDate visitDate = LocalDate.now().plusDays(7);

		MultiValueMap<String, String> visit = new LinkedMultiValueMap<>();
		visit.add("date", visitDate.toString());
		visit.add("description", "Rabies booster");
		ResponseEntity<String> response = postForm("/owners/" + ownerId + "/pets/" + petId + "/visits/new", visit);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
		Pet rex = this.owners.findById(ownerId).orElseThrow().getPet("Rex");
		assertThat(rex.getVisits()).anySatisfy(v -> {
			assertThat(v.getDescription()).isEqualTo("Rabies booster");
			assertThat(v.getDate()).isEqualTo(visitDate);
		});
		assertThat(get("/owners/" + ownerId).getBody()).contains("Rabies booster").contains(visitDate.toString());
	}

	@Test
	@DisplayName("Controlled failure: a pet born in the future is rejected and nothing is persisted")
	void petBornInTheFutureIsRejected() {
		int ownerId = createOwner(uniqueLastName());

		ResponseEntity<String> response = postForm("/owners/" + ownerId + "/pets/new",
				petForm("Nemo", LocalDate.now().plusMonths(1), "bird"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(this.owners.findById(ownerId).orElseThrow().getPets()).isEmpty();
	}

	@Test
	@DisplayName("Security (Sonar java:S4684): extra parameters on the add-pet form cannot modify the owner")
	void addPetRequestCannotModifyTheOwner() {
		String lastName = uniqueLastName();
		int ownerId = createOwner(lastName);

		// Crafted request: a valid pet plus owner fields that the pet form does not
		// contain
		MultiValueMap<String, String> form = petForm("Max", LocalDate.now().minusYears(1), "dog");
		form.add("firstName", "Hacked");
		form.add("lastName", "Hacked");
		form.add("telephone", "0000000000");
		ResponseEntity<String> response = postForm("/owners/" + ownerId + "/pets/new", form);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
		Owner owner = this.owners.findById(ownerId).orElseThrow();
		assertThat(owner.getPet("Max")).as("the pet itself is added").isNotNull();
		assertThat(owner.getFirstName()).as("owner first name unchanged").isEqualTo("Sami");
		assertThat(owner.getLastName()).as("owner last name unchanged").isEqualTo(lastName);
		assertThat(owner.getTelephone()).as("owner telephone unchanged").isEqualTo("0612345678");
	}

	private static MultiValueMap<String, String> petForm(String name, LocalDate birthDate, String type) {
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("name", name);
		form.add("birthDate", birthDate.toString());
		form.add("type", type);
		return form;
	}

}
