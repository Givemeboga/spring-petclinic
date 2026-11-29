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

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledInNativeImage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.samples.petclinic.owner.OwnerRepository;
import org.springframework.samples.petclinic.owner.PetTypeCount;
import org.springframework.samples.petclinic.owner.RecentVisit;
import org.springframework.samples.petclinic.vet.VetRepository;
import org.springframework.test.context.aot.DisabledInAotMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(WelcomeController.class)
@DisabledInNativeImage
@DisabledInAotMode
class WelcomeControllerTests {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private OwnerRepository owners;

	@MockitoBean
	private VetRepository vets;

	@Test
	void welcome() throws Exception {
		mockMvc.perform(get("/")).andExpect(status().isOk()).andExpect(view().name("welcome"));
	}

	@Test
	void welcomeShowsClinicOverview() throws Exception {
		given(this.owners.count()).willReturn(10L);
		given(this.owners.countPets()).willReturn(13L);
		given(this.owners.countVisits()).willReturn(4L);
		given(this.vets.count()).willReturn(6L);
		given(this.owners.countPetsByType())
			.willReturn(List.of(new PetTypeCount("cat", 4L), new PetTypeCount("dog", 4L)));
		given(this.owners.findRecentVisits(PageRequest.of(0, WelcomeController.RECENT_VISITS))).willReturn(
				List.of(new RecentVisit(6, "Jean", "Coleman", "Samantha", "cat", LocalDate.of(2013, 1, 4), "spayed")));

		mockMvc.perform(get("/"))
			.andExpect(status().isOk())
			.andExpect(model().attribute("ownerCount", 10L))
			.andExpect(model().attribute("petCount", 13L))
			.andExpect(model().attribute("visitCount", 4L))
			.andExpect(model().attribute("vetCount", 6L))
			.andExpect(model().attribute("petsByType", hasSize(2)))
			.andExpect(model().attribute("recentVisits", hasSize(1)))
			.andExpect(content().string(containsString("Samantha")));
	}

	@Test
	void welcomeUsesClinicTimeZone() throws Exception {
		Object now = mockMvc.perform(get("/"))
			.andExpect(status().isOk())
			.andReturn()
			.getModelAndView()
			.getModel()
			.get("now");

		ZoneId clinicZone = ZoneId.of("Africa/Tunis");
		assertThat(now).isInstanceOf(LocalDateTime.class);
		ZonedDateTime shown = ((LocalDateTime) now).atZone(clinicZone);
		assertThat(Duration.between(shown, ZonedDateTime.now(clinicZone)).abs()).isLessThan(Duration.ofMinutes(1));
	}

	@Test
	void welcomeWithEmptyClinic() throws Exception {
		mockMvc.perform(get("/"))
			.andExpect(status().isOk())
			.andExpect(model().attribute("recentVisits", hasSize(0)))
			.andExpect(model().attribute("petsByType", hasSize(0)));
	}

}
