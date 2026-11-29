/*
 * Copyright 2012-2026 the original author or authors.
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

import org.springframework.format.annotation.DateTimeFormat;

/**
 * Form object for adding and editing a {@link Pet}. Requests are bound to this class, not
 * to the JPA entity (mass assignment protection, Sonar rule java:S4684). Validation is
 * done by {@link PetValidator}.
 */
public class PetForm {

	/** Not bindable (disallowed in the controller): copied from the stored pet. */
	private Integer id;

	private String name;

	@DateTimeFormat(pattern = "yyyy-MM-dd")
	private LocalDate birthDate;

	private PetType type;

	static PetForm from(Pet pet) {
		PetForm form = new PetForm();
		form.id = pet.getId();
		form.name = pet.getName();
		form.birthDate = pet.getBirthDate();
		form.type = pet.getType();
		return form;
	}

	/**
	 * Copies the editable fields onto the entity. The id and the visits are never
	 * touched.
	 */
	void applyTo(Pet pet) {
		pet.setName(this.name);
		pet.setBirthDate(this.birthDate);
		pet.setType(this.type);
	}

	public boolean isNew() {
		return this.id == null;
	}

	public Integer getId() {
		return this.id;
	}

	public void setId(Integer id) {
		this.id = id;
	}

	public String getName() {
		return this.name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public LocalDate getBirthDate() {
		return this.birthDate;
	}

	public void setBirthDate(LocalDate birthDate) {
		this.birthDate = birthDate;
	}

	public PetType getType() {
		return this.type;
	}

	public void setType(PetType type) {
		this.type = type;
	}

}
