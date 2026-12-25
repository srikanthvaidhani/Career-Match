# Career Match release history

Changes from V2.0 through V5.4, newest first. Older notes describe earlier versions.

## V5.4

Refresh the same tab on the profile, matches or job details page to keep your edits, selected skills, filters, sort and loaded results. Refresh does not start a new provider search. If a live search was still loading, only completed batches are restored. Use Find more jobs to continue when available.

The line about LinkedIn, Unstop and the 20-role threshold was removed from the results heading. Matching and fallback rules remain unchanged.

The browser saves parsed resume text, edited fields and results in tab session storage. File bytes and API keys are excluded. Use Edit profile and Clear resume to erase the snapshot. Switching modes discards the previous mode’s snapshot. Browser session recovery can restore closed tabs. Storage limits or disabled storage may prevent restoration. Data from earlier versions cannot be restored.

## V5.3 — Project skills in Demo and Live

Review Skills from projects below the technical skills. Recognised additional technologies start checked. Uncheck any you did not use. A technology already in Technical Skills counts once. If you remove it from Technical Skills, check whether it still appears under projects.

Editing Projects in the review section triggers a fresh scan on the Career Match server. Job providers receive search terms and location without the project text. The technical skill weighting stays unchanged. Checked skills affect role selection, scoring, missing skills and simulations.

Detection uses a dictionary. Check ambiguous words and unfamiliar layouts, and add missed technologies manually.

## V5.2

Both modes start in India. The country selector stays in results filters. Highest Match sorts scores from high to low across companies and sources. Unrated jobs appear last. Live also offers Top companies first.

Live prioritises LinkedIn and Unstop application links for the 15 employers listed in V5.1. If fewer than 20 priority jobs match the active filters, alternatives from other employers and platforms fill the list toward 20. Show all includes remaining filtered jobs. Filters are respected even when no roles qualify. The score formula is unchanged.

## V5.1

Live results require a fresher role, a recognised employer name and an HTTPS application link on linkedin.com or unstop.com or their subdomains. Publisher labels alone are insufficient. Name matching cannot verify the identity of a recruiter.

The 15 companies are TCS, Accenture, Infosys, Wipro, HCLTech, Cognizant, Capgemini, Tech Mahindra, Deloitte, IBM, Amazon, Microsoft, Google, LTIMindtree and Genpact.

A search can return zero matches. Select a specific employer to prioritise it. Find more jobs continues pending searches. A transient query failure allows the next query to proceed. Demo retains its sample catalogue.

## V5.0

1. Separate listings retain their own publisher and application destination. Repeated IDs or links within the same source, employer and location are suppressed.
2. Live searches work in batches. Priority employers appear first in one list. Preferred sources include LinkedIn, Unstop, Naukri, Indeed, Foundit, Internshala, Glassdoor and direct employer listings. Other sources supplement smaller result sets. Coverage depends on the two providers.
3. Live starts in India. Change country in the results filters.
4. The Job Board filter has been removed.
5. Open Smart Skill Demand Analyser above the results to see which missing skill occurs most often. Change the filters to recalculate. Grouping likely reposts is approximate and only affects this analysis.
6. Open a role with missing skills and expand What-If Skill Simulator. Select skills and reset to compare estimated scores. This leaves the actual profile, eligibility and score unchanged.

## V4.0

The same results list prioritizes selected employers. Highest Match ranks by score within each group, including when new pages are merged. Changing the sort option changes the order within each group. Priority never adds points to a match or bypasses fresher and warning checks.

The Live list recognizes TCS, Accenture, Infosys, Wipro, HCLTech, Cognizant, Capgemini, Tech Mahindra, Deloitte, IBM, Amazon, Microsoft, Google, LTIMindtree and Genpact. Employers.java contains the list and common aliases. Matching uses the provider's employer name. This cannot establish that an employer is genuine. Check the original posting before applying.

Demo illustrates the same ordering with two fictional priority employers, Dune Labs and Aster Labs. No real employer is used to simulate hiring.

Automatic searches aim for 30 unique fresher listings. Supply, duplicate removal, experience requirements, provider limits and filters affect the count. A targeted employer query can return zero results. No sample listings are added to Live.

## V3.0

1. Live is the default server mode. Local Demo uses its own launcher and a visible sample badge.
2. Fresher role selection, pagination and request limits are managed on the backend.
3. Added Jooble India fallback, source merging, duplicate removal and temporary caching.
4. Added risk badges, reasons and confirmation for suspicious application links including alternate links.

## V2.2

- Removed the second country selector and summary panel above job cards. Country and targeted searches now live in Filters.
- Removed the experienced roles option. Candidates see jobs accepting zero experience or entry-level titles without a detected prior experience requirement. Check original descriptions for exceptions.
- Live suggests up to three roles and shows the request budget. It remembers up to 30 searches while reviewing the same profile and mode. Pagination is manual for each role.
- See source labels, filter by board and find additional provider application links on job details. The independent board shortcuts below results do not import or score external search pages.
- Demo keeps the full 150-job catalogue for testing and displays the fresher subset.

## V2.1

- Removed Career Preference from profile review. Confirmed skills suggest the search role. Find a role on the results page allows an override.
- Added All Countries with explicit one-country searches. Combined results are limited to the countries searched in this session. A country label indicates the market searched. Confirm employment location and eligibility on the listing.
- Added a country filter and targeted Live searches. Company selections such as TCS and Accenture can now be sent to JSearch. The application expands TCS to Tata Consultancy Services. Company availability is never guaranteed.
- Apply Filters reuses up to 20 matching searches in memory for an unchanged profile and mode. Selecting a new market or requesting a new page can consume quota. Reloading clears the cache and profile.
- Replaced page numbers with the JSearch continuation cursor. Identical IDs, URLs and duplicate postings are suppressed.
- Normalised common proficiency labels and Core Java while preserving the original resume text. Improved detection of explicit bullet lists of required skills. Unknown requirements can still leave jobs unrated.
- Retained 150 fictional Indian vacancies, the existing scoring weights, optional Overleaf links, Windows launchers and port 9090.

## V2.0

| Page | Earlier behaviour | V2 |
|---|---|---|
| Home | Instant mode switching, sample count badge | Local Manrope wordmark, gear and briefcase logo, matching favicon and accessible confirmation. The profile survives mode changes. |
| Review | Skills could leak in from project prose and fields could be silently absent | Dedicated technical section parser, editable chips, reviewed defaults, required profile fields, independent grading alternatives and searchable role and country menus |
| Results | Preferences could put a weaker match first | Highest Match, explicit fresher protection, country-dependent locations, searchable employers, aliases, salary bands and manual pagination |
| Details | Long scoring explanation and a built-in editing and export workflow | Plain-language explanation, three skill lists, independent eligibility, personalized advice, clipboard fallback and external Overleaf link |

## Changes to matching

Confirmed technical skills, experience and education carry 60%, 25% and 15%. Project descriptions only guide recommendations. Fixed accidental substring and related-skill credit, checked salary boundaries, and kept missing data distinct from a zero value. Sample Indian roles remain separate from live results.

## Checks and limitations

Java unit tests, Node tests, 20 sample parses, Chromium responsive checks and mocked provider cases are documented in DEVELOPMENT_STATUS.md. Real API responses vary in detail. Conservative extraction may leave a listing unrated. City data and employer suggestions are illustrative and incomplete. Verify all dates, grades, requirements and external links before applying.
