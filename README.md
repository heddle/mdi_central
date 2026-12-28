# MDI Central Potentials

Solves the Schrödinger equation for a particle whose potential energy depends
only on its distance from the center, as in an atom or a nucleus. Built on
[MDI](https://github.com/heddle/mdi).

![The 3d state of hydrogen, with its effective potential, levels and averages](docs/barrier.png)

![The levels of a neutron in a nucleus](docs/nucleus.png)

## Build and run

You need Java 17 or later and Maven.

```bash
mvn compile exec:java
```

## What it does

- **Potentials**: Coulomb, screened Coulomb, a spherical well, an infinite one, a
  harmonic oscillator, and the Woods–Saxon well of nuclear physics. Move the
  sliders and everything follows.
- **The effective potential** adds the energy of going around, so you can see
  the centrifugal barrier grow with ℓ.
- **The radial wave** u = rR is in the middle plot. Below it is either R or the
  chance u² of being at each distance, shaded where E is below the effective
  potential.
- **Trial energies**: drag the energy line anywhere, and the wave runs away far
  out unless the energy is a level.
- **Levels** shows every level by ℓ, and which ones share an energy.
- **Averages** gives the energies ⟨V⟩ and ⟨T⟩, with the kinetic energy split into
  moving in and out and going around, and the usual distances.
- **Labs** has 10 experiments, from hydrogen and screening to a nucleus and a
  muonic atom.
- Units are eV and nm, MeV and fm, or ħ = m = e = 1, with any mass.
- Press the **i** button on a view for a page about it. Right-click a plot to
  save a picture.

Levels are named as in atomic physics, with n = nodes + ℓ + 1, except in MeV and
fm. There they are named as in nuclear physics, with nodes + 1.

## Write a lab

**File > Save Potential** keeps yours as JSON. These fields can be added in a
text editor: `title`, `notes`, `l`, `nodes` for the level to start at, or `energy`
for a trial, and `chance`, which is `true` to show u² in the bottom plot.

## How it works

`edu.cnu.mdi.central.model` has no Swing. With r = eˣ and u = √r f, the radial
equation has nothing singular at the center, and even steps in x go from far
inside the potential to millions of times its size.

- **Each step is the exponential of a matrix** (a fourth-order Magnus method), so
  it is good both where the wave wiggles and where it dies away.
- **No level is missed.** The number of zeros of the solution at any energy is
  the number of levels below it, and each level is found by halving an interval
  on that count.
- **A state is built from both ends** and joined at the outer turning point.
- Levels are found for ℓ up to 6. Any that are left out lie above all of those shown.

## Test

```bash
mvn verify
```

Energies, averages and waves are checked against exact results for hydrogen, the
oscillator and both square wells, against published levels for the screened
potential, and against a separate grid method for random Woods–Saxon wells. Each
lab is checked to do what its notes say.

The desktop check needs a display. It uses mouse events and saves screenshots in
`target/`:

```bash
mvn test-compile exec:java -Dexec.mainClass=edu.cnu.mdi.central.view.DesktopSmoke -Dexec.classpathScope=test
```

## License

[MIT](LICENSE). Copyright 2026 David Heddle.
