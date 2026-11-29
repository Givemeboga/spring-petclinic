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
import java.time.ZoneId;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Form object for booking a {@link Visit}. Requests are bound to this class, not to the
 * JPA entity (mass assignment protection, Sonar rule java:S4684).
 */
public class VisitForm {

	/**
	 * Defaults to tomorrow, like {@link Visit}: a visit is always booked in the future.
	 */
	@DateTimeFormat(pattern = "yyyy-MM-dd")
	private LocalDate date = LocalDate.now(ZoneId.systemDefault()).plusDays(1);

	@NotBlank
	@Size(max = 255)
	private String description;

	Visit toVisit() {
		Visit visit = new Visit();
		visit.setDate(this.date);
		visit.setDescription(this.description);
		return visit;
	}

	/** The form only ever creates visits. */
	public boolean isNew() {
		return true;
	}

	public LocalDate getDate() {
		return this.date;
	}

	public void setDate(LocalDate date) {
		this.date = date;
	}

	public String getDescription() {
		return this.description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

}
