# Cómo se trabaja en este repo

El proyecto usa **Git Flow** en versión simple: dos ramas permanentes y ramas cortas para cada tarea.
Todo entra por pull request.

## Ramas

| Rama | Para qué | Sale de | Entra a |
|---|---|---|---|
| `main` | Código estable | | |
| `develop` | Junta las tareas terminadas antes de pasarlas a `main` | `main` | `main` |
| `feat/…`, `fix/…`, `perf/…`, `docs/…` | Una tarea | `develop` | `develop` |
| `hotfix/…` | Arreglo urgente de algo roto en `main` | `main` | `main` |

No se usan ramas `release/…`: hay una sola versión en uso y no hace falta estabilizarla aparte.

## De la tarea a `main`

1. Crear la rama desde `develop` actualizada:

   ```bash
   git switch develop && git pull --ff-only
   git switch -c feat/nombre-corto
   ```

2. Hacer commits en formato [Conventional Commits](https://www.conventionalcommits.org/es/): `feat:`,
   `fix:`, `perf:`, `docs:`, `test:`, `chore:`.
3. Abrir el PR hacia `develop`. Si cambia la lectura de ofertas, probarlo en un teléfono antes de mergear.
4. Con la CI en verde, mergear con **Rebase and merge**. GitHub borra la rama.
5. Cuando lo que hay en `develop` está listo, abrir un PR de `develop` a `main` y mergearlo igual.
6. Alinear `develop`, como se explica abajo.

`main` está protegida: solo acepta pull requests con la CI en verde, y no se puede borrar ni forzar.
Nunca se mergea a `main` desde la compu.

## Alinear `develop` después de pasar a `main`

"Rebase and merge" copia los commits con otro identificador, y GitHub borra `develop` al mergear su PR.
Por eso, después de cada pase, `develop` se vuelve a crear desde `main`:

```bash
git fetch --prune origin
git diff --stat develop origin/main   # tiene que salir vacío
git switch main && git merge --ff-only origin/main
git branch -D develop
git switch -c develop && git push -u origin develop
```

Si el `diff` muestra algo, **no seguir**: puede haber trabajo en `develop` que todavía no llegó a `main`.

Conviene no tener otros PRs abiertos hacia `develop` al hacer el pase: cuando se borra la rama, GitHub
los redirige a `main`. Si pasa, hay que volver a apuntarlos a `develop`.

## Arreglos urgentes

La rama `hotfix/…` sale de `main` y vuelve a `main` por PR. Después, el arreglo también tiene que llegar a
`develop`:

- Si `develop` no tenía nada pendiente, se vuelve a crear desde `main`.
- Si tenía trabajo sin pasar, se lleva el arreglo con `git cherry-pick` en una rama y un PR a `develop`.

## Qué no va al repo

- Capturas de pantalla.
- `local.properties`, que define qué app se observa, ni el nombre de esa app en ningún archivo, commit o PR.
- Datos reales sin anonimizar: las direcciones de los fixtures llevan la altura cambiada.
