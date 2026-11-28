package org.springframework.samples.petclinic.owner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

/**
 * Pure unit tests for {@link VisitController} with a mocked {@link OwnerRepository}. They
 * check how a visit is attached to the right pet and the rule that a visit must be booked
 * in the future.
 */
@ExtendWith(MockitoExtension.class)
class VisitControllerUnitTest {

	private static final int OWNER_ID = 1;

	private static final int PET_ID = 10;

	@Mock
	private OwnerRepository owners;

	private VisitController controller;

	private Owner owner;

	private Pet pet;

	@BeforeEach
	void setUp() {
		this.controller = new VisitController(this.owners);
		this.pet = new Pet();
		this.pet.setId(PET_ID);
		this.pet.setName("Rex");
		this.owner = new Owner();
		this.owner.setId(OWNER_ID);
		this.owner.addPet(this.pet);
	}

	@Test
	@DisplayName("Loading the visit form prepares a new visit attached to the requested pet")
	void loadPetWithVisitPreparesNewVisit() {
		given(this.owners.findById(OWNER_ID)).willReturn(Optional.of(this.owner));
		Map<String, Object> model = new HashMap<>();

		Visit visit = this.controller.loadPetWithVisit(OWNER_ID, PET_ID, model);

		assertThat(this.pet.getVisits()).contains(visit);
		assertThat(model).containsEntry("pet", this.pet).containsEntry("owner", this.owner);
	}

	@Test
	@DisplayName("Error case: asking for a pet that does not belong to the owner fails with a clear message")
	void unknownPetThrows() {
		given(this.owners.findById(OWNER_ID)).willReturn(Optional.of(this.owner));

		assertThatThrownBy(() -> this.controller.loadPetWithVisit(OWNER_ID, 99, new HashMap<>()))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("Pet with id 99 not found for owner with id 1");
	}

	@Test
	@DisplayName("A visit booked for tomorrow is added to the pet and the owner is saved")
	void futureVisitIsBookedAndSaved() {
		Visit visit = visit(LocalDate.now().plusDays(1));
		RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

		String view = this.controller.processNewVisitForm(this.owner, PET_ID, visit, bindingResult(visit), redirect);

		verify(this.owners).save(this.owner);
		assertThat(this.pet.getVisits()).contains(visit);
		assertThat(view).isEqualTo("redirect:/owners/{ownerId}");
		assertThat(redirect.getFlashAttributes().get("message")).isEqualTo("Your visit has been booked");
	}

	@Test
	@DisplayName("Error case: a visit dated today or in the past is rejected and nothing is saved")
	void pastVisitIsRejected() {
		Visit visit = visit(LocalDate.now());
		BindingResult result = bindingResult(visit);

		String view = this.controller.processNewVisitForm(this.owner, PET_ID, visit, result,
				new RedirectAttributesModelMap());

		verify(this.owners, never()).save(any());
		assertThat(result.hasFieldErrors("date")).isTrue();
		assertThat(view).isEqualTo("pets/createOrUpdateVisitForm");
	}

	private static Visit visit(LocalDate date) {
		Visit visit = new Visit();
		visit.setDate(date);
		visit.setDescription("Annual vaccination");
		return visit;
	}

	private static BindingResult bindingResult(Visit visit) {
		return new BeanPropertyBindingResult(visit, "visit");
	}

}
