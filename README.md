# Weather forecast web application — Developer guide
This is a web application for reading regional weather forecast based on user input address, in particular zip code in input address. 
For optimization purpose the forecast results are cached with a TTL of 30 mins. 

## How to run
```bash
    mvn spring-boot:run
```

>Note after executing the above command from a CLI (command line interface) open a browser and enter the URL `http://localhost:8080` to navigate to web app root. 