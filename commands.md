# How to run a spring boot project with env variables workign fine
.\mvnw.cmd spring-boot:run


# Your Exact Render Database Environment Variables
## DB_URL:

### Plaintext
jdbc:postgresql://ep-ancient-sound-bsrno5ta-pooler.c-7.ap-southeast-1.aws.neon.tech/neondb?sslmode=require
(Note: We dropped &channel_binding=require because standard Java/PostgreSQL JDBC drivers can sometimes choke on channel_binding=require with pooled connections—sslmode=require is all Spring Boot needs.)

DB_USERNAME: neondb_owner

DB_PASSWORD: <paste the password  hid>