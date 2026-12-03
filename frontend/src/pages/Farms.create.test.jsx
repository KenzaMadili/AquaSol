
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import Farms from "./Farms";
import { server } from "../test/server";

describe("Farm creation", () => {
    it("creates a farm and displays it in the list", async () => {
        let receivedBody;

        server.use(
            http.get("/api/farms/:id/parcels", () => HttpResponse.json([{ id: 9, areaHectares: 4 }])), http.get("/api/irrigation/soil", () => HttpResponse.json([])), http.get("/api/farms", () => HttpResponse.json([])),
            http.post("/api/farms", async ({ request }) => {
                receivedBody = await request.json();

                return HttpResponse.json(
                    {
                        id: 25,
                        ...receivedBody,
                        ownerId: 1,
                    },
                    { status: 201 },
                );
            }),
        );

        const user = userEvent.setup();

        render(
            <MemoryRouter>
                <Farms />
            </MemoryRouter>,
        );

        await user.click(
            await screen.findByRole("button", { name: "+ Create farm" }),
        );

        await user.type(screen.getByLabelText("Farm name"), "New Farm");
        await user.type(screen.getByLabelText("Location"), "Marrakech");
        await user.type(screen.getByLabelText("Total area (hectares)"), "12.5");

        await user.click(screen.getByRole("button", { name: "Create farm" }));

        expect(await screen.findByText("Farm created successfully.")).toBeInTheDocument();
        expect(screen.getByRole("heading", { name: "New Farm" })).toBeInTheDocument();

        expect(receivedBody).toEqual({
            name: "New Farm",
            location: "Marrakech",
            areaHectares: 12.5,
        });
    });

    it("does not submit an invalid farm", async () => {
        const user = userEvent.setup();

        server.use(
            http.get("/api/farms/:id/parcels", () => HttpResponse.json([{ id: 9, areaHectares: 4 }])), http.get("/api/irrigation/soil", () => HttpResponse.json([])), http.get("/api/farms", () => HttpResponse.json([])),
        );

        render(
            <MemoryRouter>
                <Farms />
            </MemoryRouter>,
        );

        await user.click(
            await screen.findByRole("button", { name: "+ Create farm" }),
        );

        await user.click(screen.getByRole("button", { name: "Create farm" }));

        expect(await screen.findByText("Farm name is required.")).toBeInTheDocument();
        expect(screen.getByText("Location is required.")).toBeInTheDocument();
        expect(screen.getByText("Farm area is required.")).toBeInTheDocument();
    });

    it("displays validation errors returned by the backend", async () => {
        server.use(
            http.get("/api/farms/:id/parcels", () => HttpResponse.json([{ id: 9, areaHectares: 4 }])), http.get("/api/irrigation/soil", () => HttpResponse.json([])), http.get("/api/farms", () => HttpResponse.json([])),
            http.post("/api/farms", () =>
                HttpResponse.json(
                    {
                        message: "Donnees invalides",
                        details: {
                            name: "Le nom est obligatoire",
                        },
                    },
                    { status: 400 },
                ),
            ),
        );

        const user = userEvent.setup();

        render(
            <MemoryRouter>
                <Farms />
            </MemoryRouter>,
        );

        await user.click(
            await screen.findByRole("button", { name: "+ Create farm" }),
        );

        await user.type(screen.getByLabelText("Farm name"), "Test Farm");
        await user.type(screen.getByLabelText("Location"), "Marrakech");
        await user.type(screen.getByLabelText("Total area (hectares)"), "10");

        await user.click(screen.getByRole("button", { name: "Create farm" }));

        expect(await screen.findByRole("alert")).toHaveTextContent("Donnees invalides");
        expect(screen.getByText("Le nom est obligatoire")).toBeInTheDocument();
    });
});
