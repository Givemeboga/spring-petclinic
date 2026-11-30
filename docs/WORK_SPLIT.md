# Work split, originality and AI-assistant usage

> **Template.** Each member completes and signs their own parts. Replace `Member A/B/C` with the names
> used in [TASKS.md](TASKS.md). Keep the content factual and verifiable (pull requests, commits, reviews).

## 1. Team

| Member | Name | GitHub account | Main areas |
|--------|------|----------------|------------|
| Member A | Youssef Ben Chaouacha | Givemeboga | Git strategy, Jenkins pipeline, Nexus, Kubernetes deployment |
| Member B | Jasser Fattouhi | Fattouhi | Tests, UI redesign, monitoring |
| Member C | Iheb Ben Massoud | IhebBM | SonarQube, Docker / Compose, DevSecOps, documentation |

## 2. Work split by requirement

From [TASKS.md](TASKS.md). Proof = pull requests authored and reviewed (GitHub), commits
(`git shortlog -sn baseline-upstream..`).

| Requirement | Tasks | Owner | Reviewer | Pull requests |
|-------------|-------|-------|----------|---------------|
| E01 Git & traceability | T01, T02 | Member A | TODO | #1 |
| E02 Pipeline as code | T03 | Member A | TODO | #3, #4 |
| E03 Build, version | T04 | Member A | TODO | #3 |
| E04 Unit tests | T05 | Member B | TODO | #2 |
| E05 Integration tests | T06, T07 | Member B | TODO | #2 |
| E06 SonarQube | T08, T09 | Member C | TODO | #5, #6 |
| E07 Nexus | T10 | Member A | TODO | #7 |
| E08 Docker, Compose | T11, T12 | Member C | TODO | #8, #11 |
| E09 Kubernetes | T13, T14 | Member A | TODO | #12 |
| J3.5 UI redesign | T15 | Member B | TODO | #16, #18 |
| E10 Monitoring | T16, T17 | Member B | TODO | #17 |
| E11 DevSecOps | T18 | Member C | TODO | #19 |
| E12 Operability | T19 | Member C | TODO | TODO |
| Evidence, report, demo | T20 | All | | TODO |
| Releases 4.0.0, 4.1.0 | | TODO | TODO | #9, #10, #13, #14, #15 |

## 3. Individual contributions

Each member writes 5–10 lines: what they built, a difficulty they solved, what they reviewed for the
others, and what they learned.

### Member A — TODO (name)

TODO

### Member B — TODO (name)

TODO

### Member C — TODO (name)

TODO

### Shared work

TODO: pair sessions, joint decisions (e.g. local environment, registry choice), reviews.

## 4. Originality declaration

We, the undersigned members of the team, declare that:

- this project is our own work, carried out for the "Projet fil rouge DevOps / DevSecOps" (ESPRIM,
  2026–2027);
- the application **Spring PetClinic** is an open-source project by the Spring team
  ([spring-projects/spring-petclinic](https://github.com/spring-projects/spring-petclinic), Apache License
  2.0); its original state is tagged `baseline-upstream` and only the work after that tag is ours;
- every third-party component (tools, base images, libraries, fonts, icons) is used under its licence and
  listed in the documentation (versions in [SECURITY.md](SECURITY.md), fonts and icons in [DESIGN.md](DESIGN.md));
- every external source we relied on (documentation, articles, examples) is cited in the report;
- no secret, password or personal data is published in the repository.

| Member | Name | Date | Signature |
|--------|------|------|-----------|
| Member A | | | |
| Member B | | | |
| Member C | | | |

## 5. AI-assistant usage declaration

The specification requires a declaration of the use of AI assistants. Each member completes it for
their own work. Be precise: the jury may ask any member to explain any part of the project.

| Member | Tool(s) used | For what (e.g. explanations, drafting, code suggestions, review, debugging) | Parts of the project concerned | How the output was checked (tests, review, rerun, documentation) |
|--------|--------------|------------------------------------------------------------------------------|--------------------------------|------------------------------------------------------------------|
| Member A | Youssef Ben Chaouacha | Givemeboga | TODO | TODO |
| Member B | Jasser Fattouhi | Fattouhi | TODO | TODO |
| Member C | Iheb Ben Massoud | IhebBM | TODO | TODO |

Statement (to keep or adapt):

> We used the tools listed above as assistants. We reviewed, tested and understood everything that was
> kept; we are responsible for every line of the repository and every statement of the report, and each
> of us can explain and reproduce the parts they own. Proofs were produced by running the pipeline, the
> tests and the procedures ourselves, as recorded in [EVIDENCE.md](EVIDENCE.md).

| Member | Name | Date | Signature |
|--------|------|------|-----------|
| Member A | | | |
| Member B | | | |
| Member C | | | |
