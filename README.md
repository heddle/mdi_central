# MDI Central Potentials

Solves the Schrödinger equation for a particle whose potential energy depends
only on its distance from the center, as in an atom or a nucleus. Built on
[MDI](https://github.com/heddle/mdi) and
[MDI 3D](https://github.com/heddle/mdi-3D).

![A 3d orbital of hydrogen, with a slice through it](docs/orbital.png)

![A mixture of 1s and 2p, half a period after the start](docs/mixture.png)

![The 3d state of hydrogen, with its effective potential, levels and averages](docs/barrier.png)

![The levels of a neutron in a nucleus](docs/nucleus.png)

![Neutron levels in lead, with magic numbers and measured energies](docs/lead.png)

![A beam meets a hard ball and leaves a shadow](docs/beam.png)

![A resonance, where the wave stays inside the barrier for a while](docs/resonance.png)

## Run the prebuilt download

[Download the latest runnable ZIP](https://github.com/heddle/mdi_central/releases/latest/download/mdi_central-runnable.zip) · [Release notes](https://github.com/heddle/mdi_central/releases/latest).

With Java 17 or newer installed, extract the entire ZIP, open a terminal in the
extracted folder, and run:

```bash
java -jar mdi_central.jar
```

Keep the bundled `lib` folder next to the JAR. No Maven build is required.

Before publication, the release workflow smoke-tests the runnable ZIP on Linux,
Windows, Intel macOS, and Apple Silicon macOS with Java 17, launching it without
Maven.

## Build from source

You need Java 17 or later and Maven.

```bash
mvn compile exec:java
```

## What it does

- **Potentials**: Coulomb, screened Coulomb, a spherical well, an infinite one, a
  harmonic oscillator, and the Woods–Saxon well of nuclear physics. Move the
  sliders and everything follows. **Pushes away** turns a Coulomb potential or a
  well upside down.
- **Spin** matters in **Nucleus, with spin**, which adds a spin–orbit force. Each
  level then has a j, and 1f splits into 1f7/2 and 1f5/2.
- **Quarks** attract like charges close together, with a force that stays the same
  far apart. Energies are then the masses of particles, in GeV.
- **The effective potential** adds the energy of going around, so you can see
  the centrifugal barrier grow with ℓ.
- **The radial wave** u = rR is in the middle plot. Below it is either R or the
  chance u² of being at each distance, shaded where E is below the effective
  potential.
- **Trial energies**: drag the energy line anywhere, and the wave runs away far
  out unless the energy is a level.
- **Levels** shows every level by ℓ, and which ones share an energy.
  **Shells** marks the wide gaps with the number of particles that fit in below,
  which gives the magic numbers. Circles are measured energies, in labs 25 and 27
  to 29.
- **Averages** gives the energies ⟨V⟩ and ⟨T⟩, with the kinetic energy split into
  moving in and out and going around, and the usual distances.
- **Orbital** shows the state in three dimensions: a surface that holds a chosen
  share of the chance, colored by the phase of the wave. Choose the lobes that
  chemists draw or states with a definite m, and cut it open to see inside.
- **Slice** shows the same state in a plane through the center.
- **Mixtures move.** Mix two levels and press Play. The cloud swings or turns
  with the period of the light that goes with the two levels.
- **Scattering** starts when you drag the energy above zero. The radial wave is
  then drawn against the wave without the potential, and the two differ only by a
  phase shift far out.
- **Cross Sections** shows the total cross section or the phase shifts against
  energy, and the cross section against angle, with the Born approximation if you
  like. Click in the upper plot to choose the energy.
- **Scattered Wave** is a picture of the beam as it goes past. Press Play to see
  the waves move, or show only the scattered part or the chance |ψ|². Point at it
  to read the wave there, and turn the wheel to come closer.
- **Labs** has 29 experiments, from hydrogen and screening to a nucleus, a muonic
  atom, the shapes of orbitals, an atom that gives off light, a resonance,
  Rutherford's experiment, magic numbers, and charmonium.
- Units are eV and nm, MeV and fm, GeV and fm, or ħ = m = e = 1, with any mass.
- Press the **i** button on a view for a page about it. Right-click a plot to
  save a picture.

Levels are named as in atomic physics, with n = nodes + ℓ + 1, except in MeV and
GeV. There they are named as in nuclear and particle physics, with nodes + 1.

## Write a lab

**File > Save Potential** keeps yours as JSON. These fields can be added in a
text editor: `title`, `notes`, `l`, `nodes` for the level to start at, or `energy`
for a trial, `chance`, which is `true` to show u² in the bottom plot, and
`orbital`, which opens Orbital and Slice. Labs 11 to 16 show what can go in it.
`scatter` opens Cross Sections and Scattered Wave, as in labs 17 to 24.
`twoJ` is twice j, for a nucleus with spin, and `measured` is a list of energies to
compare with, as in lab 27.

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
- **An orbital** is worked out on a cube of 128 points a side, or 64 if it moves, and
  `IsoSurface` in MDI 3D finds the surface. The value of the wave there comes from
  adding up the chance from the highest value down.
- **A mixture** has no time steps. Its two parts are worked out once, and only the
  phase between them changes.
- **Phase shifts** come from the same steps, matched to the free waves where the
  potential is over. The error that the steps make without a potential is taken
  off. The number of zeros tells how many times π is in each shift, so they obey
  Levinson's theorem.
- **No resonance is missed** in the plots, because more energies are put in
  wherever a shift changes quickly.
- **A Coulomb potential** is never over, so its shifts and its cross section come
  from the exact formulas.
- As many ℓ are added up as matter, up to 300. That sets the highest energy.
- Levels are found for ℓ up to 6. Any that are left out lie above all of those shown.

## What it leaves out

- Scattering is not worked out for a nucleus with spin. Use Woods–Saxon for that.
- The spins of the two quarks, and relativity. The measured masses are averaged over
  spin where the states are known, and the quarks in charmonium move at about half the speed of light.
- Protons in a nucleus also feel its charge, so the nuclear levels are for neutrons.

## Test

```bash
mvn verify
```

Energies, averages and waves are checked against exact results for hydrogen, the
oscillator and both square wells, against published levels for the screened
potential, and against a separate grid method for random Woods–Saxon wells and for a nucleus with
spin. Quarks are checked against Airy functions and hydrogen. Harmonics are
checked to be orthonormal, and the swing of 1s + 2p against its exact value. Phase shifts are checked
against the exact square well and hard ball, Numerov's method, Levinson's theorem,
the optical theorem and the Born limit. Each
lab is checked to do what its notes say.

The desktop check needs a display. It uses mouse events and saves screenshots in
`target/`:

```bash
mvn test-compile exec:java -Dexec.mainClass=edu.cnu.mdi.central.view.DesktopSmoke -Dexec.classpathScope=test
```

## License

[MIT](LICENSE). Copyright 2026 David Heddle.
