package app.cozypuzzles.content

enum class Category(val label: String) { ANIMALS("Animals"), BOOKS("Books"), MIXED("Mixed"), MINE("Mine") }

data class WordList(val id: String, val title: String, val category: Category, val words: List<String>)

object WordLists {
    const val MIXED_ID = "mixed"

    val all: List<WordList> = listOf(
        animals("cats", "Cats", "Tabby, Whiskers, Purr, Kitten, Calico, Siamese, Persian, Bengal, Meow, Paws, Catnip, Pounce, Claws, Ragdoll, Maine Coon, Sphynx, Tuxedo, Yarn, Mittens, Scratch, Burmese, Ginger, Stretch, Curious"),
        animals("dogs", "Dogs", "Beagle, Poodle, Collie, Corgi, Puppy, Fetch, Leash, Biscuit, Terrier, Spaniel, Boxer, Husky, Dalmatian, Bulldog, Kennel, Collar, Whippet, Pointer, Retriever, Labrador, Dachshund, Loyal, Bark, Walkies"),
        animals("birds", "Birds", "Robin, Sparrow, Cardinal, Heron, Osprey, Falcon, Wren, Finch, Magpie, Pelican, Puffin, Swallow, Toucan, Parrot, Kingfisher, Hummingbird, Chickadee, Bluebird, Nightingale, Goose, Stork, Flamingo, Woodpecker, Warbler"),
        animals("ocean", "Ocean Life", "Dolphin, Whale, Octopus, Seahorse, Starfish, Jellyfish, Lobster, Crab, Squid, Shark, Turtle, Coral, Clownfish, Manatee, Urchin, Oyster, Stingray, Barnacle, Anemone, Narwhal, Shrimp, Marlin, Otter, Swordfish"),
        animals("farm", "On the Farm", "Horse, Chicken, Rooster, Sheep, Goat, Donkey, Piglet, Turkey, Duck, Barn, Tractor, Alpaca, Lamb, Calf, Pasture, Hayloft, Stable, Llama, Meadow, Cattle, Orchard, Scarecrow, Pony, Fence"),
        animals("woodland", "Woodland Friends", "Badger, Squirrel, Hedgehog, Rabbit, Deer, Chipmunk, Raccoon, Beaver, Fox, Weasel, Porcupine, Moose, Skunk, Opossum, Acorn, Burrow, Mushroom, Dormouse, Bobcat, Woodchuck, Fawn, Black Bear, Thicket, Fern"),
        animals("safari", "On Safari", "Elephant, Giraffe, Zebra, Cheetah, Leopard, Hippo, Rhinoceros, Gazelle, Meerkat, Warthog, Buffalo, Hyena, Baboon, Ostrich, Wildebeest, Impala, Savanna, Crocodile, Aardvark, Jackal, Mongoose, Lion, Vulture, Antelope"),
        animals("garden", "Garden Critters", "Butterfly, Ladybug, Bumblebee, Dragonfly, Beetle, Cricket, Snail, Spider, Firefly, Earthworm, Caterpillar, Moth, Grasshopper, Honeybee, Mantis, Cicada, Toad, Katydid, Aphid, Chrysalis, Web, Nectar, Pollen, Cocoon"),
        animals("babies", "Baby Animals", "Kitten, Puppy, Foal, Calf, Lamb, Piglet, Duckling, Gosling, Cygnet, Joey, Fawn, Cub, Owlet, Tadpole, Bunny, Chick, Hatchling, Fledgling, Eaglet, Kid, Leveret, Nestling, Filly, Colt"),
        animals("snow", "Snow Animals", "Polar Bear, Penguin, Arctic Fox, Walrus, Reindeer, Snowy Owl, Seal, Beluga, Musk Ox, Ermine, Lynx, Wolverine, Husky, Orca, Caribou, Lemming, Albatross, Iceberg, Glacier, Tundra, Krill, Ptarmigan, Blizzard, Wolf"),
        books("library", "At the Library", "Shelves, Librarian, Catalog, Borrow, Return, Quiet, Reading, Novel, Atlas, Archive, Magazine, Reference, Bookcart, Stacks, Checkout, Card, Dictionary, Newspaper, Study, Story Time, Ladder, Desk, Research, Browse"),
        books("genres", "Genres", "Mystery, Romance, Fantasy, Thriller, Horror, Memoir, Biography, Western, Poetry, Drama, Satire, Comedy, Adventure, Gothic, Fable, History, Travel, Crime, Essay, Folklore, Dystopian, Humor, Classic, Mythology"),
        books("authors", "Famous Authors", "Austen, Dickens, Bronte, Tolkien, Christie, Twain, Shelley, Orwell, Hemingway, Woolf, Tolstoy, Steinbeck, Alcott, Morrison, Wharton, Hugo, Melville, Verne, Kipling, Angelou, Baldwin, Atwood, Poe, Stoker"),
        books("characters", "Classic Characters", "Sherlock, Dracula, Heathcliff, Matilda, Gatsby, Pinocchio, Aslan, Gandalf, Ishmael, Scrooge, Darcy, Alice, Watson, Paddington, Eeyore, Dorothy, Peter Pan, Ivanhoe, Hamlet, Ophelia, Jane Eyre, Frodo, Marple, Oliver"),
        books("parts", "Parts of a Book", "Chapter, Cover, Spine, Index, Preface, Glossary, Title, Margin, Epilogue, Prologue, Page, Footnote, Binding, Contents, Paragraph, Appendix, Dedication, Jacket, Foreword, Caption, Plot, Heading, Blurb, Endpaper"),
        books("fairytales", "Fairy Tales", "Cinderella, Rapunzel, Princess, Dragon, Castle, Witch, Wolf, Giant, Beanstalk, Slipper, Pumpkin, Goblin, Magic, Prince, Troll, Gretel, Hansel, Mermaid, Snow White, Spindle, Mirror, Enchanted, Kingdom, Godmother"),
        books("detective", "Whodunit", "Detective, Clue, Suspect, Alibi, Motive, Evidence, Witness, Culprit, Footprint, Poison, Butler, Mansion, Secret, Inspector, Red Herring, Cipher, Sleuth, Ransom, Disguise, Puzzle, Victim, Weapon, Magnifier, Solved"),
        books("fantasy", "Fantasy Worlds", "Wizard, Dragon, Unicorn, Griffin, Phoenix, Quest, Sword, Spell, Potion, Kingdom, Elves, Dwarf, Amulet, Sorcerer, Portal, Prophecy, Castle, Knight, Centaur, Wand, Pegasus, Oracle, Shield, Tavern"),
        books("cozy", "A Cozy Read", "Blanket, Teacup, Armchair, Fireplace, Bookmark, Slippers, Candle, Cocoa, Pillow, Lamplight, Cushion, Rainy Day, Cookies, Sweater, Window Seat, Kettle, Hammock, Quilt, Coffee, Paperback, Snuggle, Hush, Lantern, Biscotti"),
        books("poetry", "Poetry Corner", "Sonnet, Haiku, Verse, Rhyme, Stanza, Limerick, Ballad, Couplet, Meter, Metaphor, Simile, Lyric, Rhythm, Imagery, Quatrain, Symbol, Refrain, Epic, Muse, Elegy, Acrostic, Alliteration, Laureate, Villanelle"),
    )

    fun inCategory(category: Category): List<WordList> = all.filter { it.category == category }

    fun find(id: String): WordList? = if (id == MIXED_ID) mixed() else all.firstOrNull { it.id == id }

    /** Animals and books shuffled together. */
    fun mixed(): WordList =
        WordList(MIXED_ID, "A Bit of Both", Category.MIXED, all.flatMap { it.words }.distinct())

    private fun animals(id: String, title: String, words: String) = list(id, title, Category.ANIMALS, words)
    private fun books(id: String, title: String, words: String) = list(id, title, Category.BOOKS, words)
    private fun list(id: String, title: String, category: Category, words: String) =
        WordList(id, title, category, words.split(", "))
}
