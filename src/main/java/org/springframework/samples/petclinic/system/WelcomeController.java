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
package org.springframework.samples.petclinic.system;

import org.springframework.data.domain.PageRequest;
import org.springframework.samples.petclinic.owner.OwnerRepository;
import org.springframework.samples.petclinic.vet.VetRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Home page: a read-only overview of the clinic (counts, pets per type, latest visits).
 */
@Controller
class WelcomeController {

	static final int RECENT_VISITS = 5;

	private final OwnerRepository owners;

	private final VetRepository vets;

	WelcomeController(OwnerRepository owners, VetRepository vets) {
		this.owners = owners;
		this.vets = vets;
	}

	@GetMapping("/")
	public String welcome(Model model) {
		model.addAttribute("ownerCount", this.owners.count());
		model.addAttribute("petCount", this.owners.countPets());
		model.addAttribute("visitCount", this.owners.countVisits());
		model.addAttribute("vetCount", this.vets.count());
		model.addAttribute("petsByType", this.owners.countPetsByType());
		model.addAttribute("recentVisits", this.owners.findRecentVisits(PageRequest.of(0, RECENT_VISITS)));
		return "welcome";
	}

}
