# Sprint 12 — Sprint Plan

- **Sprint ID:** `S12`
- **Name:** MCP server (used by you / any Agent)
- **Depends on:** S01–S10 complete (don't forget current sub-sprints); independent of S11.

## Goal

> Implement an **MCP server** exposing `three_d_java` mesh operations to any agent. Pure JDK 17.

## Committed

| ID | Story | Pts |
|----|-------|-----|
| S12-01 | MCP protocol (JSON-RPC 2.0) over **stdio** scaffold. | 5 |
| S12-02 | `initialize`, `tools/list`, `tools/call`, `ping`. | 3 |
| S12-03 | Mesh tools: add primitive, `MeshOps`, transform, undo/redo, inspect, export. | 5 |
| S12-04 | Scene tools: list/select, save/load. | 3 |
| S12-05 | Screenshot/render-preview scaffold (offscreen wireframe PNG; no shading required). | 3 |
| S12-06 | `submit_feedback`. | 1 |

**Total:** 20 pts. 

## Transport

**stdio** JSON-RPC 2.0. (HTTP later.) No external MCP lib; pure JDK. 

## Prereq

**Complete current sub-sprints first.** 
