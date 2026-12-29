import { act, renderHook } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { cityLabel, inCity, parseCity } from "./city";

const KEY = "point.city";

/** A cidade ativa é lida na carga do módulo: cada "visita" importa uma cópia nova. */
async function freshModule() {
  vi.resetModules();
  return import("./city");
}

const activeCity = async () => {
  const city = await freshModule();
  return city.cityLabel(renderHook(() => city.useCity()).result.current);
};

describe("normalização da cidade digitada", () => {
  it.each([
    ["sao paulo", "São Paulo, SP"],
    ["guarapari", "Guarapari, ES"],
    ["  VITORIA  ", "Vitória, ES"],
    ["sao    paulo", "São Paulo, SP"],
    ["rio de janeiro , rj", "Rio de Janeiro, RJ"],
  ])("%j vira %j", (typed, label) => {
    expect(cityLabel(parseCity(typed)!)).toBe(label);
  });

  it("mantém cidade fora das sugestões, com a UF em maiúsculas", () => {
    expect(parseCity("  Vila Velha, es ")).toEqual({ name: "Vila Velha", state: "ES" });
  });

  it("não troca por uma sugestão de outro estado", () => {
    expect(parseCity("vitoria, ba")).toEqual({ name: "vitoria", state: "BA" });
  });

  it("recusa texto vazio", () => {
    expect(parseCity("   ")).toBeNull();
    expect(parseCity(" , es")).toBeNull();
  });
});

describe("cidade ativa no storage", () => {
  beforeEach(() => localStorage.clear());

  it("usa Guarapari quando não há nada salvo", async () => {
    expect(await activeCity()).toBe("Guarapari, ES");
  });

  it("lê a cidade salva", async () => {
    localStorage.setItem(KEY, "São Paulo, SP");
    expect(await activeCity()).toBe("São Paulo, SP");
  });

  it("persiste a troca e a mantém na visita seguinte", async () => {
    const city = await freshModule();
    const { result } = renderHook(() => city.useCity());

    act(() => city.setCity({ name: "Vitória", state: "ES" }));

    expect(result.current).toEqual({ name: "Vitória", state: "ES" });
    expect(localStorage.getItem(KEY)).toBe("Vitória, ES");
    expect(await activeCity()).toBe("Vitória, ES");
  });

  it("cai para Guarapari quando a leitura do storage falha", async () => {
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => {
      throw new Error("bloqueado");
    });
    expect(await activeCity()).toBe("Guarapari, ES");
  });

  it("troca a cidade mesmo sem conseguir gravar", async () => {
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => {
      throw new Error("bloqueado");
    });
    const city = await freshModule();
    const { result } = renderHook(() => city.useCity());

    act(() => city.setCity({ name: "Vitória", state: "ES" }));

    expect(result.current.name).toBe("Vitória");
  });
});

describe("filtro de estabelecimentos pela cidade", () => {
  const places = [
    { city: "Guarapari", state: "ES" },
    { city: "São Paulo", state: "SP" },
    { city: "SAO PAULO ", state: "sp" },
    { city: "Vitória", state: "ES" },
    { city: "Vitória", state: "BA" },
  ];
  const filter = (typed: string) => places.filter((p) => inCity(p, parseCity(typed)!));

  it("ignora acentos, caixa e espaços", () => {
    expect(filter("sao paulo")).toEqual([places[1], places[2]]);
  });

  it("respeita a UF quando informada", () => {
    expect(filter("Vitória, ES")).toEqual([places[3]]);
  });

  it("sem UF, aceita o nome em qualquer estado", () => {
    expect(filter("vila velha")).toEqual([]);
    expect(places.filter((p) => inCity(p, { name: "vitoria" }))).toEqual([places[3], places[4]]);
  });
});
