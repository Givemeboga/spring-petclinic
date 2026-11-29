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
	@DisplayName("Loading the visit form puts the owner and the pet in the model and prepares an empty visit")
	void loadPetWithVisitPreparesNewVisit() {
		given(this.owners.findById(OWNER_ID)).willReturn(Optional.of(this.owner));
		Map<String, Object> model = new HashMap<>();

		VisitForm form = this.controller.loadPetWithVisit(OWNER_ID, PET_ID, model);

		assertThat(form.getDate()).isEqualTo(LocalDate.now().plusDays(1));
		assertThat(form.getDescription()).isNull();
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
		given(this.owners.findById(OWNER_ID)).willReturn(Optional.of(this.owner));
		VisitForm form = visitForm(LocalDate.now().plusDays(1));
		RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

		String view = this.controller.processNewVisitForm(OWNER_ID, PET_ID, form, bindingResult(form), redirect);

		verify(this.owners).save(this.owner);
		assertThat(this.pet.getVisits())
			.anySatisfy(v -> assertThat(v.getDescription()).isEqualTo("Annual vaccination"));
		assertThat(view).isEqualTo("redirect:/owners/{ownerId}");
		assertThat(redirect.getFlashAttributes().get("message")).isEqualTo("Your visit has been booked");
	}

	@Test
	@DisplayName("Error case: a visit dated today or in the past is rejected and nothing is saved")
	void pastVisitIsRejected() {
		VisitForm form = visitForm(LocalDate.now());
		BindingResult result = bindingResult(form);

		String view = this.controller.processNewVisitForm(OWNER_ID, PET_ID, form, result,
				new RedirectAttributesModelMap());

		verify(this.owners, never()).save(any());
		assertThat(result.hasFieldErrors("date")).isTrue();
		assertThat(view).isEqualTo("pets/createOrUpdateVisitForm");
	}

	private static VisitForm visitForm(LocalDate date) {
		VisitForm form = new VisitForm();
		form.setDate(date);
		form.setDescription("Annual vaccination");
		return form;
	}

	private static BindingResult bindingResult(VisitForm form) {
		return new BeanPropertyBindingResult(form, "visit");
	}

}
