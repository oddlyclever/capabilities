# One Maven group per module family

ADR-0001 · 2026-11-30 · Status: accepted
Keywords: maven groupId, coordinates, why is the family name repeated, media:media-webp, wayfinder:wayfinder-raster, move a module to another repository, split a module into its own repo, gradle project dropped from classpath, same project name in two folders, nested gradle project name collision, shared group com.oddlyclever, artifactId without prefix, dependency skill name, com-oddlyclever-media-media-webp

## Context

The modules here are grouped into families: `media` holds `webp` and `image`, and `wayfinder` holds its base module and six parts. Families also live in other repositories, and a family is expected to move: from one repository to another, or out into a repository of its own, as it grows or as its users change. A move must not change what its consumers depend on, because a coordinate is a released surface and every consumer pays for a change to it.

Until now every module published under one group, `com.oddlyclever`, with the family carried only in the artifactId, `com.oddlyclever:media-webp`. That had two problems.

- **A family's identity was spread across a shared space.** Nothing in the coordinate said where the family ended, so a family that moved took artifactIds out of a group other families still used, and two repositories publishing into one group would have to coordinate every artifactId they ever chose.
- **Gradle took same-named parts for one project.** Inside a build, Gradle identifies a project by `group:name`, and a nested project's name is only its leaf: `:media:webp` is `webp`. Two parts with the same leaf under one group, `:media:compose` and `:wayfinder:compose`, are then the same project, and one is dropped from the classpath without an error. Tested on Gradle 9.8.0, the dependency resolved as `project ':b:compose' -> project ':a:compose'`. No two parts here share a leaf yet; the next `compose` part would.

## Decision

Every family has its own Maven group, `com.oddlyclever.<family>`, and its name appears in every identifier the family owns: its folder, its Gradle subtree, its group, its package root and each artifactId.

| | Family base | Part |
|---|---|---|
| Folder | `<family>/` | `<family>/<part>/` |
| Gradle path | `:<family>` | `:<family>:<part>` |
| Coordinates | `com.oddlyclever.<family>:<family>` | `com.oddlyclever.<family>:<family>-<part>` |
| Package | `com.oddlyclever.<family>` | `com.oddlyclever.<family>.<part>` |
| Dependency skill | `com-oddlyclever-<family>-<family>` | `com-oddlyclever-<family>-<family>-<part>` |

A family that is only a grouping has no base, as `media` has none. A module in no family is a family of one, `com.oddlyclever.platform:platform`. Each build file sets its group as a literal and its `base.archivesName` to its artifactId.

The family name is doubled on purpose, and each copy does its own job:

- **In the group**, it makes the family a namespace of its own: it can move anywhere and take its coordinates with it, and its parts never meet another family's in Gradle's `group:name`.
- **In the artifactId**, it names the artifact wherever the group is not shown. A jar, a KLIB, a Kotlin module name or an iOS framework is named by the artifactId alone, in a consumer's `libs` folder, a classpath listing or a crash report. `webp-0.0.9.jar` says nothing about where it came from and clashes with any other `webp`; `media-webp-0.0.9.jar` does neither. It also left every artifactId as it already was.
- **In the dependency skill's name**, it comes from the rule, not from a choice. A library's skill is named after its full coordinate, `group:artifact` lowercased with every other run of characters made one hyphen. The rule is the same everywhere so that a consumer's tooling can work out a dependency's skill name from the coordinate alone. So `com.oddlyclever.media:media-webp` ships `com-oddlyclever-media-media-webp`, repetition included.

**The group is the root of the Kotlin package and the Android namespace.** A family's base module and a family of one use the group as both, `com.oddlyclever.platform`. A part appends its own name, `com.oddlyclever.media.webp`. A part cannot use the bare group, because two Android libraries may not share a namespace: `webp` and `image` would both generate `com.oddlyclever.media.R`. Each build file derives the namespace from its group, `"${project.group}.webp"`, so the two cannot drift apart: a namespace that did not match its group has caused trouble before, and a hand-written one is easy to leave behind when a group changes. Keeping the namespace under the group means a consumer finds a class in the family it depends on, and a family that moves takes its packages with it, unchanged.

## Alternatives rejected

- **One shared group, `com.oddlyclever`.** The previous rule. It gives shorter coordinates and one place on a repository to browse, which is all it gives. It is the source of both problems above: same-named parts become one project, and no family can leave without leaving its artifacts in a group others still publish to.
- **The family in the group only, `com.oddlyclever.media:webp`.** It avoids the repetition, but the artifactId is all most tools show, and a bare `webp` or `cache` clashes in a consumer's build and in every file named after it. It would also have renamed every artifact.
- **The group built from a catalog prefix, `"${libs.versions.group.get()}.media"`.** It would keep `com.oddlyclever` in one place. But a published group must never change, and a literal cannot change by accident. A literal also moves with the family, with no catalog entry to bring along or to differ in the new repository. And a catalog entry named `group` is exactly what a module copied from an older template would read as its whole group, bringing the shared group back.

## Consequences

- **Easier:** a family moves between repositories, or into one of its own, without a consumer changing a coordinate. Two families can each have a `compose` or a `cache` part. Every identifier of a module can be read off its family and part.
- **Harder:** coordinates are longer and read as repetitive, `com.oddlyclever.wayfinder:wayfinder-raster`, and the skill names more so. A composite-build consumer must substitute every module explicitly, `substitute(module("com.oddlyclever.media:media-webp")).using(project(":media:webp"))`, because Gradle knows the part as `com.oddlyclever.media:webp`, which matches no coordinate. That was already true of nested parts and is now true of every module.
- **Given up:** the coordinates and skill names of every module released so far. Nothing was published to Maven Central yet, so only composite-build and `mavenLocal` consumers had to follow the change.
- **Unverified:** that verifying `com.oddlyclever` on Maven Central covers publishing to `com.oddlyclever.<family>` with no further verification. We believe it does; check it before the first publication.
