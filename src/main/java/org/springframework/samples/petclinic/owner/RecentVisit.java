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

/**
 * Read-only view of a visit with the pet and owner it belongs to, used on the home page.
 *
 * @param ownerId the owner's identifier, for linking to the owner page
 * @param ownerFirstName the owner's first name
 * @param ownerLastName the owner's last name
 * @param petName the pet's name
 * @param petType the pet type name, for example {@code cat}
 * @param date the visit date
 * @param description what happened during the visit
 */
public record RecentVisit(Integer ownerId, String ownerFirstName, String ownerLastName, String petName, String petType,
		LocalDate date, String description) {

}
