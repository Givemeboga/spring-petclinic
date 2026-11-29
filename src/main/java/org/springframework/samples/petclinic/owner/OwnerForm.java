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

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Form object for creating, editing and searching {@link Owner}s.
 * <p>
 * Web requests are bound to this class, never directly to the JPA entity: a request can
 * only set the fields declared here, and the controller copies them explicitly onto the
 * entity (protection against mass assignment, Sonar rule java:S4684). Field names and
 * validation rules are the same as on {@link Owner}, so the templates are unchanged.
 */
public class OwnerForm {

	/** Not bindable (disallowed in the controller): copied from the stored owner. */
	private Integer id;

	@NotBlank
	@Size(max = 30)
	private String firstName;

	@NotBlank
	@Size(max = 30)
	private String lastName;

	@NotBlank
	@Size(max = 255)
	private String address;

	@NotBlank
	@Size(max = 80)
	private String city;

	@NotBlank
	@Pattern(regexp = "\\d{10}", message = "{telephone.invalid}")
	private String telephone;

	static OwnerForm from(Owner owner) {
		OwnerForm form = new OwnerForm();
		form.id = owner.getId();
		form.firstName = owner.getFirstName();
		form.lastName = owner.getLastName();
		form.address = owner.getAddress();
		form.city = owner.getCity();
		form.telephone = owner.getTelephone();
		return form;
	}

	/**
	 * Copies the editable fields onto the entity. The id and the pets are never touched.
	 */
	void applyTo(Owner owner) {
		owner.setFirstName(this.firstName);
		owner.setLastName(this.lastName);
		owner.setAddress(this.address);
		owner.setCity(this.city);
		owner.setTelephone(this.telephone);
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

	public String getFirstName() {
		return this.firstName;
	}

	public void setFirstName(String firstName) {
		this.firstName = firstName;
	}

	public String getLastName() {
		return this.lastName;
	}

	public void setLastName(String lastName) {
		this.lastName = lastName;
	}

	public String getAddress() {
		return this.address;
	}

	public void setAddress(String address) {
		this.address = address;
	}

	public String getCity() {
		return this.city;
	}

	public void setCity(String city) {
		this.city = city;
	}

	public String getTelephone() {
		return this.telephone;
	}

	public void setTelephone(String telephone) {
		this.telephone = telephone;
	}

}
