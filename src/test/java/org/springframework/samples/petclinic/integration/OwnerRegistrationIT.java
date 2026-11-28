package org.springframework.samples.petclinic.integration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.samples.petclinic.owner.Owner;

/**
 * End-to-end scenarios around owners: web form → controller → validation → JPA → MySQL.
 */
class OwnerRegistrationIT extends AbstractMySqlIT {

	@Test
	@DisplayName("Create owner → persisted in MySQL → retrieved on the owner details page")
	void newOwnerIsPersistedAndShown() {
		String lastName = uniqueLastName();

		int ownerId = createOwner(lastName);

		Owner saved = this.owners.findById(ownerId).orElseThrow();
		assertThat(saved.getLastName()).isEqualTo(lastName);
		assertThat(saved.getCity()).isEqualTo("Ariana");
		assertThat(saved.getTelephone()).isEqualTo("0612345678");

		ResponseEntity<String> page = get("/owners/" + ownerId);
		assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(page.getBody()).contains(lastName).contains("15 Avenue Habib Bourguiba");
	}

	@Test
	@DisplayName("Controlled failure: an owner with an invalid telephone is rejected and nothing is persisted")
	void invalidOwnerIsRejectedAndNotPersisted() {
		String lastName = uniqueLastName();

		ResponseEntity<String> response = postForm("/owners/new", ownerForm(lastName, "12AB"));

		// The form is displayed again (no redirect) with the validation message
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).contains("Telephone must be a 10-digit number");
		assertThat(this.owners.findByLastNameStartingWith(lastName, Pageable.unpaged())).isEmpty();
	}

	@Test
	@DisplayName("Searching by last name returns the owners of the seeded dataset")
	void searchReturnsSeededOwners() {
		// data.sql seeds two owners named Davis: Betty and Harold
		ResponseEntity<String> page = get("/owners?lastName=Davis");

		assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(page.getBody()).contains("Betty Davis").contains("Harold Davis");
	}

}
