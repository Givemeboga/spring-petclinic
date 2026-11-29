package org.springframework.samples.petclinic.owner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

/**
 * Pure unit tests for {@link PetController} with mocked repositories. They focus on the
 * business rules applied when a pet is added: birth date in the future, duplicate name
 * detected by the database, and unexpected database errors.
 */
@ExtendWith(MockitoExtension.class)
class PetControllerUnitTest {

	private static final String PET_FORM = "pets/createOrUpdatePetForm";

	private static final int OWNER_ID = 1;

	@Mock
	private OwnerRepository owners;

	@Mock
	private PetTypeRepository types;

	private PetController controller;

	private Owner owner;

	@BeforeEach
	void setUp() {
		this.controller = new PetController(this.owners, this.types);
		this.owner = new Owner();
		this.owner.setId(OWNER_ID);
		this.owner.setFirstName("Alice");
		this.owner.setLastName("Martin");
	}

	@Test
	@DisplayName("A valid new pet is attached to its owner, saved, and the user is redirected to the owner page")
	void validPetIsAddedAndSaved() {
		given(this.owners.findById(OWNER_ID)).willReturn(Optional.of(this.owner));
		PetForm form = petForm("Rex", LocalDate.now().minusYears(2));
		RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

		String view = this.controller.processCreationForm(OWNER_ID, form, bindingResult(form), redirect);

		verify(this.owners).saveAndFlush(this.owner);
		assertThat(this.owner.getPet("Rex")).isNotNull();
		assertThat(this.owner.getFirstName()).isEqualTo("Alice");
		assertThat(view).isEqualTo("redirect:/owners/{ownerId}");
		assertThat(redirect.getFlashAttributes().get("message")).isEqualTo("New Pet has been Added");
	}

	@Test
	@DisplayName("Error case: a pet born in the future is rejected and nothing is saved")
	void petBornInTheFutureIsRejected() {
		given(this.owners.findById(OWNER_ID)).willReturn(Optional.of(this.owner));
		PetForm form = petForm("Rex", LocalDate.now().plusDays(1));
		BindingResult result = bindingResult(form);

		String view = this.controller.processCreationForm(OWNER_ID, form, result, new RedirectAttributesModelMap());

		verify(this.owners, never()).saveAndFlush(any());
		assertThat(result.hasFieldErrors("birthDate")).isTrue();
		assertThat(view).isEqualTo(PET_FORM);
	}

	@Test
	@DisplayName("Error case: a duplicate name refused by the database unique constraint becomes a form error")
	void duplicateNameFromDatabaseBecomesFieldError() {
		given(this.owners.findById(OWNER_ID)).willReturn(Optional.of(this.owner));
		PetForm form = petForm("Rex", LocalDate.now().minusYears(1));
		BindingResult result = bindingResult(form);
		given(this.owners.saveAndFlush(this.owner))
			.willThrow(new DataIntegrityViolationException("Duplicate entry for key 'UNIQUE_OWNER_PET_NAME'"));

		String view = this.controller.processCreationForm(OWNER_ID, form, result, new RedirectAttributesModelMap());

		assertThat(result.getFieldError("name")).isNotNull();
		assertThat(result.getFieldError("name").getCode()).isEqualTo("duplicate");
		assertThat(view).isEqualTo(PET_FORM);
	}

	@Test
	@DisplayName("Error case: any other database integrity error is not hidden and is propagated")
	void otherIntegrityErrorIsPropagated() {
		given(this.owners.findById(OWNER_ID)).willReturn(Optional.of(this.owner));
		PetForm form = petForm("Rex", LocalDate.now().minusYears(1));
		given(this.owners.saveAndFlush(this.owner))
			.willThrow(new DataIntegrityViolationException("Column 'type_id' cannot be null"));

		BindingResult result = bindingResult(form);
		RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

		assertThatThrownBy(() -> this.controller.processCreationForm(OWNER_ID, form, result, redirect))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	private static PetForm petForm(String name, LocalDate birthDate) {
		PetType dog = new PetType();
		dog.setId(2);
		dog.setName("dog");
		PetForm form = new PetForm();
		form.setName(name);
		form.setBirthDate(birthDate);
		form.setType(dog);
		return form;
	}

	private static BindingResult bindingResult(PetForm form) {
		return new BeanPropertyBindingResult(form, "pet");
	}

}
