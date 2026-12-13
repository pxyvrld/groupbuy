"""Summary and charts of the benchmark (docs/benchmark.md, 5.4 and 8).

Reads the raw measurements (results/raw_S1.csv, raw_S2.csv) and the accuracy test
(results/accuracy.csv), writes:

- results/summary.csv: median, p95 (nearest rank), mean number of results and, for M1,
  only_m1 / only_m3 as sums, per query and as a share of the M3 result of the same queries,
  for every (scenario, n, method, radius);
- results/summary.md: the same as tables for the thesis (Polish number format), the
  summary of the accuracy test and the direction of the haversine error;
- plots/<scenario>_czas_od_liczby_kampanii.{png,svg}: median time against the number of
  campaigns, log-log, one panel per radius, p95 as an upward whisker;
- plots/<scenario>_czas_od_promienia.{png,svg}: median time against the radius at the
  largest number of campaigns of the scenario.

Black and grey only; methods differ in marker and line style (black-and-white print).

Usage (from the repository root):
    bench/.venv/Scripts/python bench/scripts/plot.py [--results DIR] [--plots DIR]
"""

from __future__ import annotations

import argparse
import math
from pathlib import Path

import matplotlib

matplotlib.use("Agg")

import matplotlib.pyplot as plt  # noqa: E402
import numpy as np  # noqa: E402
import pandas as pd  # noqa: E402
from matplotlib.lines import Line2D  # noqa: E402
from matplotlib.ticker import FixedLocator, FuncFormatter, NullFormatter, NullLocator  # noqa: E402

BENCH_DIR = Path(__file__).resolve().parents[1]

METHODS = ["M1", "M2", "M3"]
METHOD_LABELS = {
    "M1": "M1: haversine w aplikacji",
    "M2": "M2: ST_DWithin bez indeksu",
    "M3": "M3: ST_DWithin z indeksem GiST",
}
# Marker and line style tell the methods apart in black-and-white print; grey levels help on screen.
METHOD_STYLES = {
    "M1": dict(color="#000000", linestyle="-", marker="o", markerfacecolor="#000000"),
    "M2": dict(color="#404040", linestyle=(0, (5, 2)), marker="s", markerfacecolor="white"),
    "M3": dict(color="#6e6e6e", linestyle=(0, (1, 1.5)), marker="^", markerfacecolor="#6e6e6e"),
}
SCENARIO_LABELS = {"S1": "S1 „Polska”", "S2": "S2 „Kraków”"}
NBSP = " "

# Thesis page: text width about 16 cm.
FIG_WIDTH_IN = 6.3


# --- statistics --------------------------------------------------------------------------------


def p95_nearest_rank(values: pd.Series) -> float:
    """Value at position ceil(0.95 * n) of the sorted sample (docs/benchmark.md, 5.4)."""
    ordered = np.sort(values.to_numpy())
    rank = max(math.ceil(0.95 * len(ordered)), 1)
    return float(ordered[rank - 1])


def read_raw(results: Path) -> pd.DataFrame:
    files = sorted(results.glob("raw_*.csv"))
    if not files:
        raise SystemExit(f"No raw_*.csv in {results}")
    raw = pd.concat([pd.read_csv(file) for file in files], ignore_index=True)
    raw["elapsed_ms"] = raw["elapsed_ns"] / 1e6
    return raw


def summarize(raw: pd.DataFrame) -> pd.DataFrame:
    rows = []
    for (scenario, n, method, radius), group in raw.groupby(["scenario", "n", "method", "radius_km"], sort=True):
        is_m1 = method == "M1"
        only_m1 = int(group["only_m1"].sum()) if is_m1 else None
        only_m3 = int(group["only_m3"].sum()) if is_m1 else None
        # Size of the M3 result for the same queries (M1 at 1 mln runs only the first 20 of them).
        m3_results = int((group["result_count"] - group["only_m1"] + group["only_m3"]).sum()) if is_m1 else 0
        rows.append({
            "scenario": scenario,
            "n": int(n),
            "method": method,
            "radius_km": radius,
            "samples": len(group),
            "median_ms": float(group["elapsed_ms"].median()),
            "p95_ms": p95_nearest_rank(group["elapsed_ms"]),
            "mean_results": float(group["result_count"].mean()),
            "only_m1": only_m1,
            "only_m3": only_m3,
            # The sums depend on the number of queries (100, or 20 for M1 at 1 mln): per query and as
            # a share of the M3 result of the same queries (sum over sum, also for queries with 0 results).
            "only_m1_per_query": only_m1 / len(group) if is_m1 else None,
            "only_m3_per_query": only_m3 / len(group) if is_m1 else None,
            "only_m1_pct": 100.0 * only_m1 / m3_results if m3_results else None,
            "only_m3_pct": 100.0 * only_m3 / m3_results if m3_results else None,
        })
    summary = pd.DataFrame(rows)
    summary["only_m1"] = summary["only_m1"].astype("Int64")
    summary["only_m3"] = summary["only_m3"].astype("Int64")
    for column in ("only_m1_per_query", "only_m3_per_query", "only_m1_pct", "only_m3_pct"):
        summary[column] = summary[column].astype("Float64")
    return summary.sort_values(["scenario", "n", "radius_km", "method"]).reset_index(drop=True)


def accuracy_summary(accuracy: pd.DataFrame) -> dict:
    d_e = accuracy["d_ellipsoid_m"]
    d_h = accuracy["d_haversine_m"]
    boundary = np.zeros(len(accuracy), dtype=bool)
    for radius_m in (1000.0, 5000.0, 20000.0):
        boundary |= (d_h <= radius_m) != (d_e <= radius_m)
    # Direction of the error by azimuth: north-south (meridian) and east-west, ±15° around each.
    azimuth = accuracy["azimuth_deg"] % 180
    north_south = (azimuth < 15) | (azimuth > 165)
    east_west = (azimuth > 75) & (azimuth < 105)
    return {
        "pairs": len(accuracy),
        "mean_rel": float(accuracy["rel_error"].mean()),
        "min_rel": float(accuracy["rel_error"].min()),
        "max_rel": float(accuracy["rel_error"].max()),
        "max_abs_m": float((d_h - d_e).abs().max()),
        "boundary": int(boundary.sum()),
        "shorter": int((d_h < d_e).sum()),
        "longer": int((d_h > d_e).sum()),
        "rel_north_south": float(accuracy.loc[north_south, "rel_error"].mean()),
        "rel_east_west": float(accuracy.loc[east_west, "rel_error"].mean()),
    }


# --- Polish number format ----------------------------------------------------------------------


def pl_number(value: float, decimals: int) -> str:
    text = f"{value:,.{decimals}f}"
    return text.replace(",", NBSP).replace(".", ",")


def pl_ms(value: float) -> str:
    """Time with precision suited to its size: 0,84; 14,6; 1 234."""
    if value < 10:
        return pl_number(value, 2)
    if value < 100:
        return pl_number(value, 1)
    return pl_number(value, 0)


def pl_count(n: float) -> str:
    if n >= 1_000_000 and n % 1_000_000 == 0:
        return f"{int(n // 1_000_000)}{NBSP}mln"
    if n >= 1000 and n % 1000 == 0:
        return f"{int(n // 1000)}{NBSP}tys."
    return pl_number(n, 0)


def pl_radius(radius: float) -> str:
    return pl_number(radius, 0) if float(radius).is_integer() else pl_number(radius, 1)


# --- Markdown ----------------------------------------------------------------------------------


def markdown(summary: pd.DataFrame, accuracy: dict | None) -> str:
    out = ["# Wyniki pomiarów wyszukiwania w promieniu", ""]
    out.append("Czas jednego zapytania w milisekundach: mediana i p95 (metoda najbliższej rangi), "
               "średnia liczba zwróconych kampanii. Plan badań: `docs/benchmark.md`.")
    out.append("")
    small_m1 = False
    for scenario in sorted(summary["scenario"].unique()):
        part = summary[summary["scenario"] == scenario]
        methods = [m for m in METHODS if m in set(part["method"])]
        out.append(f"## Scenariusz {SCENARIO_LABELS.get(scenario, scenario)}")
        out.append("")
        header = ["Liczba kampanii", "Promień [km]"]
        for method in methods:
            header += [f"{method} mediana", f"{method} p95"]
        header.append("Śr. liczba wyników")
        out.append("| " + " | ".join(header) + " |")
        out.append("|" + "|".join(["---:"] * len(header)) + "|")
        for (n, radius), group in part.groupby(["n", "radius_km"], sort=True):
            cells = [pl_count(n), pl_radius(radius)]
            by_method = group.set_index("method")
            for method in methods:
                if method not in by_method.index:
                    cells += ["–", "–"]
                    continue
                row = by_method.loc[method]
                mark = ""
                if row["samples"] < 100:
                    mark = "*"
                    small_m1 = True
                cells += [pl_ms(row["median_ms"]), pl_ms(row["p95_ms"]) + mark]
            # M3 is the reference set (the same as M2); M1 may differ at the radius boundary.
            reference = by_method.loc["M3"] if "M3" in by_method.index else by_method.iloc[0]
            cells.append(pl_number(reference["mean_results"], 1))
            out.append("| " + " | ".join(cells) + " |")
        out.append("")

        m1 = part[part["method"] == "M1"]
        if not m1.empty:
            out.append(f"Różnice M1 (kula) względem M3 (elipsoida), scenariusz {scenario}: kampanie tylko "
                       "w wyniku M1 i tylko w wyniku M3. Suma obejmuje wszystkie pomiary kombinacji (100, a dla "
                       "1 mln 20), więc sum nie należy porównywać między rozmiarami; do porównań służą średnia "
                       "na zapytanie i odsetek, czyli suma różnic podzielona przez sumę liczby wyników M3 dla "
                       "tych samych zapytań.")
            out.append("")
            out.append("| Liczba kampanii | Promień [km] | Pomiary | Tylko M1: suma | Tylko M1: na zapytanie | "
                       "Tylko M1: % wyników | Tylko M3: suma | Tylko M3: na zapytanie | Tylko M3: % wyników |")
            out.append("|---:|---:|---:|---:|---:|---:|---:|---:|---:|")
            for _, row in m1.iterrows():
                cells = [pl_count(row["n"]), pl_radius(row["radius_km"]), str(row["samples"])]
                for which in ("only_m1", "only_m3"):
                    pct = row[f"{which}_pct"]
                    cells += [pl_number(row[which], 0), pl_number(row[f"{which}_per_query"], 2),
                              "–" if pd.isna(pct) else pl_number(pct, 3) + "%"]
                out.append("| " + " | ".join(cells) + " |")
            out.append("")

    sample_sizes = sorted(set(summary["samples"]))
    note = "Liczba pomiarów w kombinacji: " + ", ".join(str(s) for s in sample_sizes) + "."
    if small_m1:
        note += " * p95 z mniej niż 100 pomiarów (dla M1 przy 1 mln: 20 pomiarów, 19. wartość)."
    out.append(note)
    out.append("")

    if accuracy is not None:
        out.append("## Dokładność odległości (NFR02)")
        out.append("")
        out.append("Haversine (kula, R = 6371,0088 km) względem `ST_Distance` na elipsoidzie WGS 84.")
        out.append("")
        out.append("| Pary | Średni błąd względny | Maks. błąd względny | Maks. błąd bezwzględny | "
                   "Pary z różną decyzją przy 1/5/20 km |")
        out.append("|---:|---:|---:|---:|---:|")
        out.append(f"| {accuracy['pairs']} | {pl_number(accuracy['mean_rel'] * 100, 3)}% | "
                   f"{pl_number(accuracy['max_rel'] * 100, 3)}% | {pl_number(accuracy['max_abs_m'], 1)} m | "
                   f"{accuracy['boundary']} |")
        out.append("")
        out += error_direction(summary, accuracy)
    return "\n".join(out)


STABLE_ONLY_M1 = 50


def error_direction(summary: pd.DataFrame, accuracy: dict) -> list[str]:
    """Which way the sphere errs and what it means for M1 against M3."""
    m1 = summary[summary["method"] == "M1"]
    only_m3_total = int(m1["only_m3"].sum()) if not m1.empty else None
    lines = ["**Kierunek błędu.** "
             f"Haversine daje odległość mniejszą niż elipsoida w {accuracy['shorter']} z {accuracy['pairs']} par, "
             f"większą w {accuracy['longer']}. Błąd zależy od azymutu: średnio "
             f"{pl_number(accuracy['rel_north_south'] * 100, 3)}% dla kierunku północ–południe "
             f"(±15°) i {pl_number(accuracy['rel_east_west'] * 100, 3)}% dla kierunku wschód–zachód; "
             f"najmniejszy błąd w próbie to {pl_number(accuracy['min_rel'] * 100, 4)}%."]
    if accuracy["longer"] == 0:
        lines[0] += (" Na szerokościach 49–55° oba główne promienie krzywizny elipsoidy WGS 84 są większe od "
                     "promienia kuli R = 6371,0088 km (południkowy ok. 6372–6378 km, w pierwszym wertykale ok. "
                     "6390–6393 km), więc model kuli zaniża odległość w każdym kierunku: najmniej wzdłuż "
                     "południka, najbardziej wzdłuż równoleżnika.")
    if only_m3_total == 0 and accuracy["longer"] == 0:
        # Range over combinations with enough differing campaigns to be stable (a few cases give 0,7%).
        stable = m1[m1["only_m1"] >= STABLE_ONLY_M1]["only_m1_pct"]
        share = (f"od {pl_number(stable.min(), 2)}% do {pl_number(stable.max(), 2)}% wyniku M3 w kombinacjach "
                 f"z co najmniej {STABLE_ONLY_M1} takimi kampaniami") if not stable.empty else "niewielki"
        lines[0] += (" Skutek w pomiarach: M1 nigdy nie pomija kampanii zwróconej przez M3 (tylko M3 = 0 we "
                     "wszystkich kombinacjach), a dołącza kampanie leżące tuż za granicą promienia (tylko M1 > 0). "
                     f"Ich udział, {share}, odpowiada w przybliżeniu dwukrotności błędu względnego, bo "
                     "liczba kampanii w kole rośnie z kwadratem promienia; w S2 przy 20 km jest mniejszy, bo część "
                     "pierścienia przy granicy promienia wychodzi poza obszar danych. W S2 przy 50 km różnic nie ma, "
                     "bo każde zapytanie obejmuje całą tabelę.")
    lines.append("")
    return lines


# --- charts ------------------------------------------------------------------------------------


def setup_style() -> None:
    plt.rcParams.update({
        "font.family": "DejaVu Sans",
        "font.size": 9,
        "axes.titlesize": 9,
        "axes.labelsize": 9,
        "legend.fontsize": 8,
        "xtick.labelsize": 8,
        "ytick.labelsize": 8,
        "axes.edgecolor": "#666666",
        "axes.linewidth": 0.6,
        "xtick.color": "#333333",
        "ytick.color": "#333333",
        "grid.color": "#d9d9d9",
        "grid.linewidth": 0.5,
        "lines.linewidth": 1.4,
        "lines.markersize": 5.5,
        "svg.fonttype": "none",
        "savefig.dpi": 200,
    })


def time_formatter() -> FuncFormatter:
    def fmt(value, _pos):
        if value <= 0:
            return ""
        decimals = max(0, -int(math.floor(math.log10(value))))
        return pl_number(value, decimals)
    return FuncFormatter(fmt)


def log_time_axis(ax, values: np.ndarray) -> None:
    ax.set_yscale("log")
    low, high = np.nanmin(values), np.nanmax(values)
    decades = range(math.floor(math.log10(low)), math.ceil(math.log10(high)) + 1)
    ticks = [m * 10.0 ** d for d in decades for m in (1, 2, 5)]
    ax.yaxis.set_major_locator(FixedLocator(ticks))
    ax.yaxis.set_major_formatter(time_formatter())
    ax.yaxis.set_minor_locator(NullLocator())
    ax.set_ylim(low / 1.5, high * 1.5)


def plot_method(ax, x, median, p95, method: str) -> None:
    style = METHOD_STYLES[method]
    ax.errorbar(x, median, yerr=[np.zeros(len(median)), p95 - median], color=style["color"],
                linestyle=style["linestyle"], marker=style["marker"], markerfacecolor=style["markerfacecolor"],
                markeredgecolor=style["color"], markeredgewidth=1.0, elinewidth=0.8, capsize=2.5,
                label=METHOD_LABELS[method], zorder=3)


def legend_handles(methods) -> list:
    handles = []
    for method in methods:
        style = METHOD_STYLES[method]
        handles.append(Line2D([], [], color=style["color"], linestyle=style["linestyle"], marker=style["marker"],
                              markerfacecolor=style["markerfacecolor"], markeredgecolor=style["color"],
                              label=METHOD_LABELS[method]))
    return handles


def save(fig, plots: Path, name: str) -> None:
    for suffix in ("png", "svg"):
        fig.savefig(plots / f"{name}.{suffix}", bbox_inches="tight")
    plt.close(fig)


def chart_by_size(summary: pd.DataFrame, scenario: str, plots: Path) -> None:
    part = summary[summary["scenario"] == scenario]
    radii = sorted(part["radius_km"].unique())
    methods = [m for m in METHODS if m in set(part["method"])]
    sizes = sorted(part["n"].unique())
    columns = 2 if len(radii) > 1 else 1
    rows = math.ceil(len(radii) / columns)
    fig, axes = plt.subplots(rows, columns, figsize=(FIG_WIDTH_IN, 2.5 * rows + 0.6), sharex=True, sharey=True,
                             squeeze=False)
    all_times = np.concatenate([part["median_ms"].to_numpy(), part["p95_ms"].to_numpy()])
    for index, radius in enumerate(radii):
        ax = axes[index // columns][index % columns]
        for method in methods:
            data = part[(part["radius_km"] == radius) & (part["method"] == method)].sort_values("n")
            plot_method(ax, data["n"].to_numpy(), data["median_ms"].to_numpy(), data["p95_ms"].to_numpy(), method)
        ax.set_title(f"r = {pl_radius(radius)} km")
        ax.set_xscale("log")
        ax.xaxis.set_major_locator(FixedLocator(sizes))
        ax.xaxis.set_major_formatter(FuncFormatter(lambda value, _pos: pl_count(value)))
        ax.xaxis.set_minor_formatter(NullFormatter())
        ax.xaxis.set_minor_locator(NullLocator())
        if len(sizes) > 1:
            ax.set_xlim(sizes[0] / 1.6, sizes[-1] * 1.6)
        log_time_axis(ax, all_times)
        ax.grid(True, which="major")
        ax.set_axisbelow(True)
    for index in range(len(radii), rows * columns):
        axes[index // columns][index % columns].set_visible(False)
    for ax in axes[-1]:
        ax.set_xlabel("Liczba kampanii")
    for row in axes:
        row[0].set_ylabel("Czas zapytania [ms]")
    fig.legend(handles=legend_handles(methods), loc="upper center", ncol=len(methods), frameon=False,
               bbox_to_anchor=(0.5, 1.0))
    fig.tight_layout(rect=(0, 0, 1, 0.94))
    save(fig, plots, f"{scenario}_czas_od_liczby_kampanii")


def chart_by_radius(summary: pd.DataFrame, scenario: str, plots: Path) -> None:
    part = summary[summary["scenario"] == scenario]
    largest = part["n"].max()
    part = part[part["n"] == largest]
    radii = sorted(part["radius_km"].unique())
    methods = [m for m in METHODS if m in set(part["method"])]
    fig, ax = plt.subplots(figsize=(FIG_WIDTH_IN, 3.4))
    for method in methods:
        data = part[part["method"] == method].sort_values("radius_km")
        plot_method(ax, data["radius_km"].to_numpy(), data["median_ms"].to_numpy(), data["p95_ms"].to_numpy(),
                    method)
    ax.set_xscale("log")
    ax.xaxis.set_major_locator(FixedLocator(radii))
    ax.xaxis.set_major_formatter(FuncFormatter(lambda value, _pos: pl_radius(value)))
    ax.xaxis.set_minor_locator(NullLocator())
    ax.xaxis.set_minor_formatter(NullFormatter())
    if len(radii) > 1:
        ax.set_xlim(radii[0] / 1.4, radii[-1] * 1.4)
    log_time_axis(ax, np.concatenate([part["median_ms"].to_numpy(), part["p95_ms"].to_numpy()]))
    ax.set_xlabel("Promień wyszukiwania [km]")
    ax.set_ylabel("Czas zapytania [ms]")
    ax.set_title(f"{SCENARIO_LABELS.get(scenario, scenario)}, {pl_count(largest)} kampanii")
    ax.grid(True, which="major")
    ax.set_axisbelow(True)
    # Above the plot, as in the chart by size: inside it would cover the lines.
    fig.legend(handles=legend_handles(methods), loc="upper center", ncol=len(methods), frameon=False,
               bbox_to_anchor=(0.5, 1.0))
    fig.tight_layout(rect=(0, 0, 1, 0.9))
    save(fig, plots, f"{scenario}_czas_od_promienia")


# --- main --------------------------------------------------------------------------------------


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--results", type=Path, default=BENCH_DIR / "results", help="directory with raw_*.csv")
    parser.add_argument("--plots", type=Path, default=BENCH_DIR / "plots", help="directory for the charts")
    args = parser.parse_args()

    raw = read_raw(args.results)
    summary = summarize(raw)
    summary.to_csv(args.results / "summary.csv", index=False, float_format="%.6g")

    accuracy_file = args.results / "accuracy.csv"
    accuracy = accuracy_summary(pd.read_csv(accuracy_file)) if accuracy_file.exists() else None
    (args.results / "summary.md").write_text(markdown(summary, accuracy) + "\n", encoding="utf-8")

    args.plots.mkdir(parents=True, exist_ok=True)
    setup_style()
    for scenario in sorted(summary["scenario"].unique()):
        chart_by_size(summary, scenario, args.plots)
        chart_by_radius(summary, scenario, args.plots)

    print(f"Summary: {args.results / 'summary.csv'}, {args.results / 'summary.md'}")
    print(f"Charts:  {args.plots}")


if __name__ == "__main__":
    main()
