---
name: implement-user-story
description: Implement one of Dana's user stories (US-n) from its approved design, with the contract, back end, front end and tests. Use when asked to implement, build or develop a user story.
---

# Implement a user story

## Step 1: Load the team rules
Open `AGENTS.md` at the repository root with your file-reading tool, before anything else. Follow every rule in it for the rest of this task.

## Step 2: Read the story and its design
- Find the story (US-n) in `docs/requirements.md`.
- Open its design in `docs/design/`. If its Status is not **Approved**, stop and say so. Don't write code.

## Step 3: Build in this order
Follow the design's implementation plan (section 13). Skip a step the design says is not needed.
1. Contract: `backend/api/openapi.yaml`, then regenerate both sides.
2. Back end, with its tests.
3. Front end, with its tests.

## Step 4: Check
- Back end changed: `.\gradlew.bat test` in `backend/`.
- Front end changed: `npm test`, `npm run lint` and `npm run typecheck` in `frontend/`.
- Fix what fails and run the checks again.

## Step 5: Report
End with:
- The story and the design you built from.
- The files you changed.
- Each check and its result.
- The design's standing rules (section 12), each one ticked or explained.
- Anything you left out, and why.
