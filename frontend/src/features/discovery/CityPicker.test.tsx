import { useRef, useState } from "react";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { DEFAULT, type City } from "./city";
import { SearchPill } from "./SearchPill";

/** O popover é aberto pelo botão de cidade do SearchPill; o estado fica com quem o usa. */
function Harness({ onSelect }: { onSelect: (city: City) => void }) {
  const [city, setCity] = useState(DEFAULT);
  const [open, setOpen] = useState(false);
  return (
    <>
      <SearchPill
        value=""
        onChange={() => {}}
        onSubmit={() => {}}
        inputRef={useRef(null)}
        maxLength={80}
        city={city}
        onCityChange={(next) => {
          setCity(next);
          onSelect(next);
        }}
        pickerOpen={open}
        onPickerOpenChange={setOpen}
        cityButtonRef={useRef(null)}
      />
      <p>fora do popover</p>
    </>
  );
}

async function openPicker() {
  const user = userEvent.setup();
  const onSelect = vi.fn();
  render(<Harness onSelect={onSelect} />);
  const trigger = screen.getByRole("button", { name: /cidade:/i });
  await user.click(trigger);
  const dialog = screen.getByRole("dialog", { name: "Escolher cidade" });
  return { user, onSelect, trigger, dialog };
}

const closed = () => waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());

describe("CityPicker", () => {
  it("abre com a cidade ativa marcada", async () => {
    const { trigger, dialog } = await openPicker();

    expect(trigger).toHaveAttribute("aria-expanded", "true");
    expect(within(dialog).getByRole("button", { name: "Guarapari, ES" })).toHaveAttribute("aria-pressed", "true");
  });

  it("seleciona uma cidade sugerida, fecha e devolve o foco", async () => {
    const { user, onSelect, trigger, dialog } = await openPicker();

    await user.click(within(dialog).getByRole("button", { name: "São Paulo, SP" }));

    expect(onSelect).toHaveBeenCalledExactlyOnceWith({ name: "São Paulo", state: "SP" });
    await closed();
    expect(trigger).toHaveFocus();
  });

  it("normaliza a cidade digitada", async () => {
    const { user, onSelect, dialog } = await openPicker();

    await user.type(within(dialog).getByRole("textbox", { name: "Outra cidade" }), "  vitoria {Enter}");

    expect(onSelect).toHaveBeenCalledExactlyOnceWith({ name: "Vitória", state: "ES" });
    await closed();
  });

  it("ignora Enter sem texto", async () => {
    const { user, onSelect, dialog } = await openPicker();

    await user.type(within(dialog).getByRole("textbox", { name: "Outra cidade" }), "   {Enter}");

    expect(onSelect).not.toHaveBeenCalled();
    expect(dialog).toBeInTheDocument();
  });

  it("fecha com Escape e devolve o foco ao botão", async () => {
    const { user, onSelect, trigger } = await openPicker();

    await user.keyboard("{Escape}");

    await closed();
    expect(trigger).toHaveFocus();
    expect(onSelect).not.toHaveBeenCalled();
  });

  it("fecha no clique fora sem roubar o foco", async () => {
    const { user, onSelect, trigger } = await openPicker();

    await user.click(screen.getByText("fora do popover"));

    await closed();
    expect(trigger).not.toHaveFocus();
    expect(onSelect).not.toHaveBeenCalled();
  });

  it("fecha ao clicar de novo no botão", async () => {
    const { user, trigger } = await openPicker();

    await user.click(trigger);

    await closed();
    expect(trigger).toHaveAttribute("aria-expanded", "false");
  });
});
