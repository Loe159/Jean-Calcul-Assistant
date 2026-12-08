# Unattended Factory runs

Planning → Building → Self-review → Review (PR) → Done. The owner tests in
[Jean-Calcul Preview](DEV-PREVIEW.md) during Review. Their approval queues the
merge. Agents never approve on the owner's behalf or merge.

## Every change

- [ ] Run the CI-relevant checks from the repository root.

  ```sh
  nix develop -c ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
  nix develop -c python3 scripts/check-product-text.py
  ```

- [ ] Run one Gradle client at a time per checkout: `scripts/preview`,
  `scripts/jc-preview` and `e2e/run.py` start Gradle too. Concurrent runs
  time out on the configuration-cache lock and can leave a broken entry
  (`Reusing configuration cache` then `.strings.work.bin (No such file or
  directory)`). Rerun once with `--no-configuration-cache` before reporting FAIL.
- [ ] Narrow the checks when the diff justifies it. Record the reason and
  report each check as PASS, FAIL or NOT_RUN with the command and result.
  For changes to the e2e or preview publishing scripts, also run
  `nix develop -c python3 -m unittest discover -s e2e -p 'test_*.py'`.

## Visible UI change

- [ ] Cover every affected composable, string, theme or layout change. Discover
  previews with `scripts/preview list` and add coverage where missing, following
  [compose-preview](../../.agents/skills/compose-preview/SKILL.md).

  ```sh
  scripts/preview render "$preview_fqn"
  ```

- [ ] Open each generated PNG, including the sheets, with the file-read or
  image tool. Record its path and one concrete observation per image. Fix
  preview lint findings and re-render after fixes.
- [ ] Load the [vendored impeccable skill](../../.agents/skills/impeccable/SKILL.md)
  and run context once per agent session. Set `target` to an affected source file.

  ```sh
  .agents/skills/impeccable/scripts/impeccable context --target "$target"
  ```

- [ ] Apply impeccable's [native audit](../../.agents/skills/impeccable/reference/audit.native.md)
  to the changed source and its [critique](../../.agents/skills/impeccable/reference/critique.md)
  to the rendered surfaces. These are agent playbooks. Use
  [coui-ui](../../.agents/skills/coui-ui/SKILL.md) and `DESIGN.md` wherever
  impeccable's generic platform guidance differs. Fix each P0/P1 or record a
  specific justification. Post findings and deferrals as evidence. Move any
  generated impeccable reports out of the worktree before publishing a clean
  build. Keep the engine cache outside the checkout.

## Flow change

- [ ] Run the affected flow on the [synthetic emulator](DEVICE.md) for changes
  such as navigation, keyboard/IME, insets, sheets or multi-step interactions.
  Use the card's run ID and the next unused attempt number, starting at 1.
  Carry the attempt count forward in the hand-off.

  ```sh
  nix develop -c python3 e2e/run.py --run-id "$run_id" --attempt "$attempt"
  # Open every PNG and fill visual-review.json before generating the report.
  nix develop -c python3 e2e/report.py "e2e-artifacts/$run_id/attempt-$attempt"
  ```

  The runner builds both APKs by default. The checks under Every change cover
  JVM unit tests and lint.

- [ ] Keep the hashes. Record status, a concrete observation and `opened_with`
  for each image in `visual-review.json`. Mark the deliberate
  `regression_fixture` FAIL as described in [DEVICE.md](DEVICE.md).
- [ ] Keep prior evidence and use at most three attempts for the change under
  the same run ID, including an independent Self-review run.

## Building hand-off

- [ ] Push the checked branch and record its full SHA.

  ```sh
  git push -u origin HEAD
  git rev-parse HEAD
  ```

- [ ] Post the SHA, gate results, preview list with observations, impeccable
  findings fixed or deferred with reasons, and the e2e result with its evidence
  path when applicable. Move the card to Self-review. Leave PR creation and
  the Preview Hub merge request to Self-review.

## Self-review

- [ ] Use an independent agent on a different model. Check out the pushed
  branch in a clean worktree and verify that HEAD matches the hand-off SHA and
  the remote branch before checking it.

  ```sh
  git fetch origin "$branch"
  test "$(git rev-parse HEAD)" = "$review_sha"
  test "$(git rev-parse FETCH_HEAD)" = "$review_sha"
  ```

- [ ] Run the applicable gates independently. For UI, re-render every affected
  preview at this SHA, open every PNG yourself and run the native audit and
  critique. For a flow, run the synthetic e2e and review its evidence yourself.
- [ ] Request changes and return the card to Building for a failing gate,
  unseen or unrendered UI, an unfixed P0/P1 without justification, or missing
  e2e for a flow. Record the failing check or missing evidence in the verdict.
- [ ] On approval, open the PR against `main` or reuse the existing PR after
  review fixes. Run `gh pr create` only for a new PR. Publish the approved head
  from a clean worktree and omit `--wait`. Prepare the PR body in a file and
  put numbered test steps, the expected result and the PR URL in
  `phone_steps_and_pr_url`.

  ```sh
  gh pr create --base main --head "$branch" --title "$pr_title" --body-file "$pr_body"
  pr_number=$(gh pr view "$branch" --json number --jq .number)
  scripts/jc-preview push -m "$pr_title" --ask "$what_to_test" \
    --body "$phone_steps_and_pr_url" --merge-pr "$pr_number"
  scripts/jc-preview status
  ```

- [ ] Match the returned review ID and PR number in `status`, and check the
  published build ID for the branch. The build ID ends in the short commit SHA
  and devhub pins the merge request to the full SHA. `status` has no commit filter.
  Add the review ID and **Test in Jean-Calcul Preview → approve to merge** to
  the PR body (`gh pr edit "$pr_number" --body-file "$pr_body"`). Move the
  card to Review (PR). After review fixes, repeat Self-review at the new head
  and publish a fresh merge request for the same PR.

## Evidence in the PR body

- [ ] Include the reviewed SHA and one row per check. Use PASS, FAIL or
  NOT_RUN and name the surface, renderer or device that produced the evidence.

  | Check | Result | Surface or device and evidence |
  | --- | --- | --- |
  | Compose preview for each affected surface | PASS / FAIL / NOT_RUN | Layoutlib, PNG path and observation |
  | Synthetic e2e for the affected flow | PASS / FAIL / NOT_RUN | API 35 x86_64 AVD, attempt and report |

- [ ] Keep reports, APKs and captures in the Git-ignored
  `e2e-artifacts/<run-id>/attempt-N/` as described in the
  [e2e guide](../../e2e/README.md). Provide the report and links to the available
  APK and evidence in the PR.

## When something is unavailable

- [ ] Record the specific blocker in the hand-off or PR and continue with the
  available checks. Use NOT_RUN for checks you could not execute. For missing
  KVM, try `--software-emulator` within the attempt budget. If the impeccable
  engine download fails, mark context NOT_RUN, read `PRODUCT.md` and
  `DESIGN.md` directly and use the vendored audit and critique references.
  If the hub is down, record that the owner review request is pending.
  The Self-review verdict rules still apply.
