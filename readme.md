# Minotaur v0.1

**WARNING**: this is a beta build made to use for myself and i give no guarantees on it being well written.

Minotaur is a mod that lets you couple structures to blocks (with varying blockstates)

## Usage

### /minotaur define [pos] [name]
will associate a structure of [name] to the block at [pos]
#### example:
pos points to a magenta glazed terracotta that's facing west, and name is "test". it will then associate that block with that state with "minecraft:test"

### /minotaur layer [posA] [posB] [posC] [offset]
will scan the range between posA and posB for blocks in its registry and then place the associated structures [offset] blocks appart starting at [posC]

![2025-11-11_09.35.16.png](images/2025-11-11_09.35.16.png)![2025-11-11_12.04.42.png](images/2025-11-11_12.04.42.png)

if you want to update the result, currently you need to re-run the command

### /minotaur scan [posA] [posB]
temporary way to save structure-block-mapping configurations. will scan for blocks in a vertical line, with command blocks one block to the east containing /place template [name] command, and extracting the name from it.

currently the mod does not save the mapping anywhere and only keeps it in memory, and aside from the scan command there is no way to save configuration.

**ai disclaimer**: i wrote this a while ago using ai for a very specific build project, i have since stopped using ai to write code. I'm only putting this online because a friend is asking me to, if there is a demand for it i will probably rewrite the mod to not suck and not be made by ai.