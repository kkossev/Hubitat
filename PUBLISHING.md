# Publishing Policy

## Purpose

This document defines how changes are published without breaking existing
Hubitat Community links, raw installation URLs, or Hubitat Package Manager
registrations.

## Single source of truth

`development` is the primary branch, canonical public branch, and single source
of truth. A merge into `development` is a public publication even when no GitHub
Release or version tag is created.

Only completed and tested work should be merged into `development`.

## Role of `main`

`main` is a compatibility branch retained for older links and existing HPM
repository registrations. It is not a second release channel.

Its `repository.json` must be byte-for-byte identical to
`development/repository.json`. Both catalog entry points must resolve packages
hosted in this repository to manifests on `development`, and those manifests
must install executable files from `development`.

HPM remembers the manifest URL that was used at installation time and checks
only that URL for updates. Packages installed while the catalog still pointed to
`main` therefore keep reading the manifest on `main`. For every package that has
a manifest on `main`, that copy must be synchronized at each HPM release.

Driver and app versions must not be developed or published independently on
`main`.

## Resolution model

```text
development/repository.json --+
                             +--> development manifest --> development code
main/repository.json --------+

older installations --> main manifest (synchronized copy) --> development code
```

External packages in the catalog may continue to use their own canonical
repositories and branches.

## Canonical URL policy

| Purpose | Target |
| --- | --- |
| Current publicly supported code | `development` |
| Current internal package manifest | `development` |
| Canonical HPM catalog | `development/repository.json` |
| Legacy HPM catalog entry point | `main/repository.json` |
| Legacy package manifest (older installations) | synchronized copy on `main` |
| Experimental build | feature or fix branch |
| Reproducible historical version | immutable version tag |

## HPM manifest version policy

A merge into `development` publishes the code. It does **not** publish an update
to Hubitat Package Manager users. These are two separate acts:

| Act | Effect | Frequency |
| --- | --- | --- |
| Merge into `development` | The new code is live at the raw URLs. Users can take it by installing manually or by running an HPM **Repair**. | Every completed change |
| Raise `version` in a package manifest | HPM offers the update to every installed user, pulling whatever is on `development` at that moment. | Rare — major bug fixes only |

The package manifest version is raised **deliberately and rarely**, and only the
author decides when. Reasons:

- The author does not own every supported device and cannot test every change on
  real hardware. A manifest bump pushes code to every user of the package,
  including owners of devices that were never tested against it.
- Manifest `location` URLs point at `development`, so a bump is a full public
  release of the current branch state, not of some separately vetted build.
- If the installed version works for most users, there is no reason to update
  them.

Users who want a newer build are advised to update the driver manually from the
raw `development` URL, or to run an HPM **Repair**.

**A manifest version that trails the driver version is the normal, intended
state.** It is not a defect, must never be filed as one, and must never be
"fixed" on an agent's initiative. A user reporting that HPM still offers an older
version is describing expected behaviour; the answer is "update manually or run
HPM Repair", not "the manifest is broken".

## Publishing a driver or app

The steps below describe a full publication *including* an HPM release. When the
change is only being merged to `development` — the common case — skip steps 6 and
13 and leave the manifests untouched.

Before merging into `development`:

1. Complete functional testing on a feature or fix branch.
2. Update the source driver and affected shared libraries.
3. Regenerate distributed `*_lib_included.groovy` files.
4. Update the driver or app version.
5. Update the release date and release notes.
6. Update every associated package manifest — **only when this publication is
   intended as an HPM release.** See *HPM manifest version policy*. Otherwise
   leave the manifest version, date, and release notes unchanged.
7. Include required child drivers and dependencies.
8. Confirm that all internal manifest and executable URLs use `development`.
9. Confirm that every referenced file exists.
10. Keep existing package and driver UUIDs unchanged.
11. Ensure code, generated artifacts, metadata, and documentation describe the
    same release.
12. Merge the complete change into `development`.
13. For an HPM release, copy the package manifest from `development` to the same
    path on `main`, if the package has a manifest there. Commit only that file,
    do not merge the whole `development` branch for this, and verify that the two
    files are byte-for-byte identical. Raw GitHub URLs can serve the old copy for
    about five minutes.
14. Test a fresh installation or upgrade through the public development URLs.

If testing reveals a serious problem, publish a focused corrective change to
`development`. Do not rewrite published branch history.

## Updating the package catalog

Whenever `development/repository.json` changes:

1. Validate its JSON syntax.
2. Verify every package location.
3. Confirm that packages hosted in `kkossev/Hubitat` point to manifests on
   `development`.
4. Confirm that each internal manifest installs code from `development`.
5. Copy the complete catalog to `main/repository.json`; do not maintain two
   hand-edited variants.
6. Verify that the two files are byte-for-byte identical.
7. Test package discovery using both repository URLs.
8. Confirm that both entry points resolve to the same manifests and code.

Updating the compatibility catalog does not publish driver source from `main`.

## Migrating legacy `main` references

Migrate existing internal catalog entries in small, verified batches:

1. Confirm the package manifest exists on `development`.
2. Correct its version, date, release notes, dependencies, and executable URLs.
3. Test the manifest directly from `development`.
4. Change the catalog location from `/main/` to `/development/`.
5. Test HPM discovery, installation, and upgrade.
6. Synchronize the complete catalog to `main`.

Do not change all legacy entries at once unless every target manifest has already
been validated. A gradual migration limits the impact of a bad manifest.

## Versioned releases

For an immutable historical release:

1. Select a verified commit already present in `development`.
2. Confirm that code and package metadata use the intended version.
3. Create an annotated version tag using the established naming convention.
4. Publish release notes describing user-visible changes, compatibility changes,
   supported devices, and known limitations.
5. Never move, replace, or reuse the published tag.

## Required consistency checks

Every publication must keep these synchronized:

- Driver or app version
- Generated driver version
- Required child drivers and libraries
- Manifest and executable locations
- Top-level catalog entry

An **HPM release** must additionally synchronize:

- Package manifest version
- Release date and release notes
- The manifest copy on `main`, where one exists

A publication is incomplete when any of these describes an older or different
release. A trailing **package manifest version is exempt** — it is governed by
*HPM manifest version policy* above and is expected to lag between HPM releases.

## Emergency fixes

Emergency fixes follow the normal direction:

```text
fix branch -> development -> synchronized main/repository.json if catalog changed
                          -> synchronized main manifest if it is an HPM release
```

Do not patch driver or app code on `main`. Publish the fix to `development`, then
synchronize the compatibility catalog only if its contents changed, and the
package manifest only if the fix is an HPM release.
