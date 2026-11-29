/*
 * Copyright 2012-2025 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springframework.samples.petclinic.owner;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Objects;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.validation.Valid;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Requests are bound to {@link PetForm}. The {@link Owner} is loaded from the database
 * and only displayed: it is never a handler parameter, so request parameters cannot be
 * bound onto it (mass assignment protection, Sonar rule java:S4684).
 *
 * @author Juergen Hoeller
 * @author Ken Krebs
 * @author Arjen Poutsma
 * @author Wick Dynex
 */
@Controller
@RequestMapping("/owners/{ownerId}")
class PetController {

	private static final String VIEWS_PETS_CREATE_OR_UPDATE_FORM = "pets/createOrUpdatePetForm";

	private static final String REDIRECT_OWNER_DETAILS = "redirect:/owners/{ownerId}";

	private static final String MODEL_PET = "pet";

	private static final String FIELD_NAME = "name";

	private static final String FIELD_BIRTH_DATE = "birthDate";

	private static final String ERROR_DUPLICATE = "duplicate";

	private static final String ERROR_ALREADY_EXISTS = "already exists";

	private static final String ERROR_BIRTH_DATE_IN_FUTURE = "typeMismatch.birthDate";

	private final OwnerRepository owners;

	private final PetTypeRepository types;

	public PetController(OwnerRepository owners, PetTypeRepository types) {
		this.owners = owners;
		this.types = types;
	}

	@ModelAttribute("types")
	public Collection<PetType> populatePetTypes() {
		return this.types.findPetTypes();
	}

	/** Displayed in the form header only. */
	@ModelAttribute("owner")
	public Owner findOwner(@PathVariable("ownerId") int ownerId) {
		return loadOwner(ownerId);
	}

	@ModelAttribute(MODEL_PET)
	public PetForm findPet(@PathVariable("ownerId") int ownerId,
			@PathVariable(name = "petId", required = false) Integer petId) {
		if (petId == null) {
			return new PetForm();
		}
		return PetForm.from(loadPet(loadOwner(ownerId), petId));
	}

	@InitBinder(MODEL_PET)
	public void initPetBinder(WebDataBinder dataBinder) {
		dataBinder.setValidator(new PetValidator());
		dataBinder.setDisallowedFields("id", "*.id");
	}

	@GetMapping("/pets/new")
	public String initCreationForm() {
		return VIEWS_PETS_CREATE_OR_UPDATE_FORM;
	}

	@PostMapping("/pets/new")
	public String processCreationForm(@PathVariable("ownerId") int ownerId,
			@Valid @ModelAttribute(MODEL_PET) PetForm form, BindingResult result,
			RedirectAttributes redirectAttributes) {
		Owner owner = loadOwner(ownerId);

		if (StringUtils.hasText(form.getName()) && owner.getPet(form.getName(), true) != null) {
			result.rejectValue(FIELD_NAME, ERROR_DUPLICATE, ERROR_ALREADY_EXISTS);
		}
		rejectBirthDateInTheFuture(form, result);

		if (result.hasErrors()) {
			return VIEWS_PETS_CREATE_OR_UPDATE_FORM;
		}

		Pet pet = new Pet();
		form.applyTo(pet);
		try {
			owner.addPet(pet);
			this.owners.saveAndFlush(owner);
		}
		catch (DataIntegrityViolationException ex) {
			if (!isDuplicatePetNameViolation(ex)) {
				throw ex;
			}
			result.rejectValue(FIELD_NAME, ERROR_DUPLICATE, ERROR_ALREADY_EXISTS);
			return VIEWS_PETS_CREATE_OR_UPDATE_FORM;
		}
		redirectAttributes.addFlashAttribute("message", "New Pet has been Added");
		return REDIRECT_OWNER_DETAILS;
	}

	@GetMapping("/pets/{petId}/edit")
	public String initUpdateForm() {
		return VIEWS_PETS_CREATE_OR_UPDATE_FORM;
	}

	@PostMapping("/pets/{petId}/edit")
	public String processUpdateForm(@PathVariable("ownerId") int ownerId, @PathVariable("petId") int petId,
			@Valid @ModelAttribute(MODEL_PET) PetForm form, BindingResult result,
			RedirectAttributes redirectAttributes) {
		Owner owner = loadOwner(ownerId);

		// checking if the pet name already exists for the owner
		String petName = form.getName();
		if (StringUtils.hasText(petName)) {
			Pet existingPet = owner.getPet(petName, false);
			if (existingPet != null && !Objects.equals(existingPet.getId(), petId)) {
				result.rejectValue(FIELD_NAME, ERROR_DUPLICATE, ERROR_ALREADY_EXISTS);
			}
		}
		rejectBirthDateInTheFuture(form, result);

		if (result.hasErrors()) {
			return VIEWS_PETS_CREATE_OR_UPDATE_FORM;
		}

		try {
			form.applyTo(loadPet(owner, petId));
			this.owners.saveAndFlush(owner);
		}
		catch (DataIntegrityViolationException ex) {
			if (!isDuplicatePetNameViolation(ex)) {
				throw ex;
			}
			result.rejectValue(FIELD_NAME, ERROR_DUPLICATE, ERROR_ALREADY_EXISTS);
			return VIEWS_PETS_CREATE_OR_UPDATE_FORM;
		}
		redirectAttributes.addFlashAttribute("message", "Pet details has been edited");
		return REDIRECT_OWNER_DETAILS;
	}

	private static void rejectBirthDateInTheFuture(PetForm form, BindingResult result) {
		if (form.getBirthDate() != null && form.getBirthDate().isAfter(LocalDate.now(ZoneId.systemDefault()))) {
			result.rejectValue(FIELD_BIRTH_DATE, ERROR_BIRTH_DATE_IN_FUTURE);
		}
	}

	private Owner loadOwner(int ownerId) {
		return this.owners.findById(ownerId)
			.orElseThrow(() -> new IllegalArgumentException(
					"Owner not found with id: " + ownerId + ". Please ensure the ID is correct "));
	}

	private static Pet loadPet(Owner owner, int petId) {
		Pet pet = owner.getPet(petId);
		if (pet == null) {
			throw new IllegalArgumentException(
					"Pet with id " + petId + " not found for owner with id " + owner.getId() + ".");
		}
		return pet;
	}

	private boolean isDuplicatePetNameViolation(DataIntegrityViolationException ex) {
		String message = ex.getMessage();
		return message != null && message.toLowerCase().contains("unique_owner_pet_name");
	}

}
