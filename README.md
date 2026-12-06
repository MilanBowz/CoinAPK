# CoinDetect

Een Android-applicatie die euromunten detecteert en herkent op basis van afbeeldingen. Het project maakt gebruik van **OpenCV** voor beeldverwerking en het **Strategy Pattern** om verschillende methodes voor muntsegmentatie en cirkeldetectie te kunnen combineren.

## Functionaliteiten

- Detecteren van euromunten op afbeeldingen.
- Lokaliseren van munten met behulp van cirkeldetectie.
- Kalibreren van afmetingen aan de hand van een referentieraster.
- Berekenen van de werkelijke diameter van een gedetecteerde munt in millimeters.
- Herkennen en classificeren van euromunten op basis van hun diameter.
- Visualiseren van de detectieresultaten op de oorspronkelijke afbeelding.
- Wisselen tussen verschillende segmentatie- en detectiestrategieën via de gebruikersinterface.

## Gebruikte technologieën

- **Java** – programmeertaal voor de Android-applicatie.
- **Android SDK** – ontwikkeling van de mobiele applicatie.
- **OpenCV** – beeldverwerking en cirkeldetectie.
- **Strategy Pattern** – flexibel combineren en vervangen van algoritmes.
- **ViewModel** – beheren van gegevens en beeldverwerking buiten de UI-componenten.

## Strategy Pattern

Een belangrijk ontwerpprincipe binnen dit project is het **Strategy Pattern**.

Hierdoor zijn segmentatie en detectie onafhankelijk van elkaar verwisselbaar.

De structuur bestaat uit:

- `ICoinSegmentationStrategy` – interface voor segmentatiealgoritmes.
- `ICoinDetectionStrategy` – interface voor detectiealgoritmes.
- `SegmentationStrategyFactory` – maakt de gewenste segmentatiestrategie aan.
- `DetectionStrategyFactory` – maakt de gewenste detectiestrategie aan.
- `CoinDetector` – combineert strategieën en voert de detectie uit.

Hierdoor kunnen verschillende combinaties van algoritmes getest en vergeleken worden zonder de centrale detectielogica aan te passen.

## Gebruikersinterface
Via het scherm met muntinformatie kan de gebruiker de actieve strategieën aanpassen en de detectie te vergelijken met de officiele afmetingen/kleuren.

De gebruiker kan:
1. Een segmentatiestrategie selecteren.
2. Een detectiestrategie selecteren.
3. De selectie toepassen.
4. De actieve strategieën bekijken.

De `DetectionViewModel` beheert de geselecteerde strategieën en de verwerking van afbeeldingen.

## Installatie en gebruik

1. Clone of download de repository.
2. Open het project in Android Studio.
3. Laat Gradle de benodigde dependencies synchroniseren.
4. Controleer of OpenCV correct beschikbaar is binnen het project.
5. Start de applicatie op een Android-toestel of emulator.
6. Selecteer een afbeelding om munten te detecteren.
7. Pas eventueel de segmentatie- en detectiestrategieën aan via het informatiescherm.

## TO DO

Stappenplan voor beste resultaten:
1. Detectie munt via grijswaarden
    - Enkel Muntsegmentatie uit afbeelding halen
2. HSV Detectie voor bronzen en gouden delen te detecteren
    - Dit detecteerd echte munt en vergelijking met volledige munt haalt er 1 en 2 euromunten er makkelijk uit.
3. Specifiekere Edge detection voor Kop en Muntzijde te detecteren.

## Doel van het project

Het doel van CoinDetect is om verschillende beeldverwerkingsmethodes te onderzoeken en toe te passen voor het automatisch detecteren en herkennen van euromunten.

Door gebruik te maken van het Strategy Pattern kan de werking van verschillende algoritmes flexibel worden gecombineerd en geëvalueerd.