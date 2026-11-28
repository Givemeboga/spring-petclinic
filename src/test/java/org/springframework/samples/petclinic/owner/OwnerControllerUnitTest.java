package org.springframework.samples.petclinic.owner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

/**
 * Pure unit tests for {@link OwnerController}: no Spring context, the repository is a
 * Mockito mock. They check the controller's decisions (save or not, which view, which
 * message) in isolation from the web layer and the database.
 */
@ExtendWith(MockitoExtension.class)
class OwnerControllerUnitTest {

	@Mock
	private OwnerRepository owners;

	private OwnerController controller;

	private RedirectAttributesModelMap redirectAttributes;

	@BeforeEach
	void setUp() {
		this.controller = new OwnerController(this.owners);
		this.redirectAttributes = new RedirectAttributesModelMap();
	}

	@Test
	@DisplayName("A valid new owner is saved and the user is redirected to the owner page with a success message")
	void validOwnerIsSavedAndRedirectsToDetails() {
		Owner owner = owner("Alice", "Martin");
		given(this.owners.save(owner)).willAnswer(invocation -> {
			owner.setId(42);
			return owner;
		});

		String view = this.controller.processCreationForm(owner, bindingResult(owner), this.redirectAttributes);

		verify(this.owners).save(owner);
		assertThat(view).isEqualTo("redirect:/owners/42");
		assertThat(this.redirectAttributes.getFlashAttributes().get("message"))
			.isEqualTo("Owner created (wrong on purpose)");
	}

	@Test
	@DisplayName("Error case: an owner with validation errors is not saved and the form is shown again")
	void invalidOwnerIsNotSaved() {
		Owner owner = owner("Alice", "Martin");
		BindingResult result = bindingResult(owner);
		result.rejectValue("telephone", "invalid", "Telephone must be a 10-digit number");

		String view = this.controller.processCreationForm(owner, result, this.redirectAttributes);

		verify(this.owners, never()).save(any());
		assertThat(view).isEqualTo("owners/createOrUpdateOwnerForm");
		assertThat(this.redirectAttributes.getFlashAttributes()).containsKey("error");
	}

	@Test
	@DisplayName("Error case: an update whose form id does not match the URL id is rejected and nothing is saved")
	void updateWithMismatchedIdIsRejected() {
		Owner owner = owner("Alice", "Martin");
		owner.setId(7);
		BindingResult result = bindingResult(owner);

		String view = this.controller.processUpdateOwnerForm(owner, result, 8, this.redirectAttributes);

		verify(this.owners, never()).save(any());
		assertThat(result.hasFieldErrors("id")).isTrue();
		assertThat(view).isEqualTo("redirect:/owners/{ownerId}/edit");
	}

	@Test
	@DisplayName("Error case: displaying an unknown owner fails with a clear message")
	void showUnknownOwnerThrows() {
		given(this.owners.findById(999)).willReturn(Optional.empty());

		assertThatThrownBy(() -> this.controller.showOwner(999)).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("Owner not found with id: 999");
	}

	@Test
	@DisplayName("Displaying an existing owner puts it in the model of the details view")
	void showExistingOwner() {
		Owner owner = owner("Alice", "Martin");
		owner.setId(3);
		given(this.owners.findById(3)).willReturn(Optional.of(owner));

		ModelAndView mav = this.controller.showOwner(3);

		assertThat(mav.getViewName()).isEqualTo("owners/ownerDetails");
		assertThat(mav.getModel()).containsEntry("owner", owner);
	}

	@Test
	@DisplayName("Searching a last name that matches exactly one owner goes straight to that owner")
	void searchWithSingleResultRedirectsToOwner() {
		Owner match = owner("Alice", "Martin");
		match.setId(5);
		given(this.owners.findByLastNameStartingWith(eq("Martin"), any(Pageable.class)))
			.willReturn(new PageImpl<>(List.of(match)));
		Owner criteria = new Owner();
		criteria.setLastName("  Martin ");

		String view = this.controller.processFindForm(1, criteria, bindingResult(criteria), new ExtendedModelMap(),
				this.redirectAttributes);

		assertThat(view).isEqualTo("redirect:/owners/5");
	}

	@Test
	@DisplayName("Searching a last name with no match shows the search form with a 'not found' error")
	void searchWithNoResultRejectsLastName() {
		given(this.owners.findByLastNameStartingWith(eq("Nobody"), any(Pageable.class)))
			.willReturn(new PageImpl<>(List.of()));
		Owner criteria = new Owner();
		criteria.setLastName("Nobody");
		BindingResult result = bindingResult(criteria);

		String view = this.controller.processFindForm(1, criteria, result, new ExtendedModelMap(),
				this.redirectAttributes);

		assertThat(view).isEqualTo("owners/findOwners");
		assertThat(result.getFieldError("lastName")).isNotNull();
		assertThat(result.getFieldError("lastName").getCode()).isEqualTo("notFound");
	}

	private static Owner owner(String firstName, String lastName) {
		Owner owner = new Owner();
		owner.setFirstName(firstName);
		owner.setLastName(lastName);
		owner.setAddress("12 Rue de la Liberte");
		owner.setCity("Tunis");
		owner.setTelephone("0123456789");
		return owner;
	}

	private static BindingResult bindingResult(Owner owner) {
		return new BeanPropertyBindingResult(owner, "owner");
	}

}
