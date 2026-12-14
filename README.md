
```
Seguimiento Evolutivo Cleon
├─ cleon-evo-api
│  ├─ .mvn
│  │  └─ wrapper
│  │     └─ maven-wrapper.properties
│  ├─ HELP.md
│  ├─ logs
│  │  ├─ seguimiento-evolutivo.log
│  │  ├─ seguimiento-evolutivo.log.2026-12-08.0.gz
│  │  └─ seguimiento-evolutivo.log.2026-12-09.0.gz
│  ├─ mvnw
│  ├─ mvnw.cmd
│  ├─ pom.xml
│  ├─ README.md
│  ├─ src
│  │  ├─ main
│  │  │  ├─ java
│  │  │  │  └─ ec
│  │  │  │     └─ edu
│  │  │  │        └─ tesis
│  │  │  │           └─ SeguimientoEvolutivo
│  │  │  │              ├─ client
│  │  │  │              │  ├─ AutenticacionClient.java
│  │  │  │              │  ├─ CitaMedicaClient.java
│  │  │  │              │  └─ SGHospitalizacionClient.java
│  │  │  │              ├─ config
│  │  │  │              │  ├─ RestClientConfig.java
│  │  │  │              │  ├─ SecurityConfig.java
│  │  │  │              │  └─ TokenJwtConfig.java
│  │  │  │              ├─ controller
│  │  │  │              │  ├─ AuthController.java
│  │  │  │              │  ├─ HistorialClinicoController.java
│  │  │  │              │  └─ MedicoPerfilController.java
│  │  │  │              ├─ dto
│  │  │  │              │  ├─ HistorialClinicoDTO.java
│  │  │  │              │  ├─ LoginRequestDTO.java
│  │  │  │              │  └─ MedicoPerfilDTO.java
│  │  │  │              ├─ exception
│  │  │  │              ├─ RAG
│  │  │  │              │  ├─ controller
│  │  │  │              │  │  ├─ ChatbotController.java
│  │  │  │              │  │  ├─ ConocimientoController.java
│  │  │  │              │  │  └─ DatasetClinicoController.java
│  │  │  │              │  ├─ dto
│  │  │  │              │  │  ├─ ChatPreguntaDTO.java
│  │  │  │              │  │  ├─ ChatRespuestaDTO.java
│  │  │  │              │  │  ├─ ConocimientoDTO.java
│  │  │  │              │  │  ├─ ConsultaSemanticaDTO.java
│  │  │  │              │  │  └─ ResultadoSemanticoDTO.java
│  │  │  │              │  ├─ model
│  │  │  │              │  │  ├─ ConocimientoVectorial.java
│  │  │  │              │  │  ├─ DocumentoVectorial.java
│  │  │  │              │  │  └─ FragmentoClinico.java
│  │  │  │              │  ├─ repository
│  │  │  │              │  │  └─ FragmentoClinicoRepository.java
│  │  │  │              │  ├─ service
│  │  │  │              │  │  ├─ BaseConocimientoService.java
│  │  │  │              │  │  ├─ BusquedaDatasetClinicoService.java
│  │  │  │              │  │  ├─ BusquedaSemanticaService.java
│  │  │  │              │  │  ├─ ChatbotService.java
│  │  │  │              │  │  ├─ ContextoPacienteService.java
│  │  │  │              │  │  ├─ DatasetClinicoService.java
│  │  │  │              │  │  ├─ EmbeddingService.java
│  │  │  │              │  │  ├─ FragmentacionService.java
│  │  │  │              │  │  ├─ GeneracionRespuestaService.java
│  │  │  │              │  │  ├─ ImportacionDatasetRunner.java
│  │  │  │              │  │  ├─ RespuestaClinicaService.java
│  │  │  │              │  │  └─ SeleccionContextoClinicoService.java
│  │  │  │              │  └─ util
│  │  │  │              │     └─ SimilitudCoseno.java
│  │  │  │              ├─ security
│  │  │  │              │  └─ JwtValidationFilter.java
│  │  │  │              ├─ SeguimientoEvolutivoApplication.java
│  │  │  │              └─ service
│  │  │  │                 ├─ AuthService.java
│  │  │  │                 ├─ HistorialClinicoService.java
│  │  │  │                 └─ MedicoPerfilService.java
│  │  │  └─ resources
│  │  │     ├─ application.properties
│  │  │     ├─ data
│  │  │     │  ├─ base-conocimientos.json
│  │  │     │  └─ mtsamples.csv
│  │  │     ├─ static
│  │  │     └─ templates
│  │  └─ test
│  │     └─ java
│  │        └─ ec
│  │           └─ edu
│  │              └─ tesis
│  │                 └─ SeguimientoEvolutivo
│  │                    └─ SeguimientoEvolutivoApplicationTests.java
│  └─ target
│     ├─ classes
│     │  ├─ application.properties
│     │  ├─ data
│     │  │  ├─ base-conocimientos.json
│     │  │  └─ mtsamples.csv
│     │  └─ ec
│     │     └─ edu
│     │        └─ tesis
│     │           └─ SeguimientoEvolutivo
│     │              ├─ client
│     │              │  ├─ AutenticacionClient.class
│     │              │  ├─ CitaMedicaClient.class
│     │              │  └─ SGHospitalizacionClient.class
│     │              ├─ config
│     │              │  ├─ RestClientConfig.class
│     │              │  ├─ SecurityConfig.class
│     │              │  └─ TokenJwtConfig.class
│     │              ├─ controller
│     │              │  ├─ AuthController.class
│     │              │  ├─ HistorialClinicoController.class
│     │              │  └─ MedicoPerfilController.class
│     │              ├─ dto
│     │              │  ├─ HistorialClinicoDTO.class
│     │              │  ├─ LoginRequestDTO.class
│     │              │  └─ MedicoPerfilDTO.class
│     │              ├─ exception
│     │              ├─ RAG
│     │              │  ├─ controller
│     │              │  │  ├─ ChatbotController.class
│     │              │  │  ├─ ConocimientoController.class
│     │              │  │  └─ DatasetClinicoController.class
│     │              │  ├─ dto
│     │              │  │  ├─ ChatPreguntaDTO.class
│     │              │  │  ├─ ChatRespuestaDTO.class
│     │              │  │  ├─ ConocimientoDTO.class
│     │              │  │  ├─ ConsultaSemanticaDTO.class
│     │              │  │  └─ ResultadoSemanticoDTO.class
│     │              │  ├─ model
│     │              │  │  ├─ ConocimientoVectorial.class
│     │              │  │  ├─ DocumentoVectorial.class
│     │              │  │  └─ FragmentoClinico.class
│     │              │  ├─ repository
│     │              │  │  └─ FragmentoClinicoRepository.class
│     │              │  ├─ service
│     │              │  │  ├─ BaseConocimientoService$1.class
│     │              │  │  ├─ BaseConocimientoService.class
│     │              │  │  ├─ BusquedaDatasetClinicoService.class
│     │              │  │  ├─ BusquedaSemanticaService.class
│     │              │  │  ├─ ChatbotService.class
│     │              │  │  ├─ ContextoPacienteService$Contexto.class
│     │              │  │  ├─ ContextoPacienteService.class
│     │              │  │  ├─ DatasetClinicoService$DatasetProcesado.class
│     │              │  │  ├─ DatasetClinicoService$DocumentoClinico.class
│     │              │  │  ├─ DatasetClinicoService.class
│     │              │  │  ├─ EmbeddingService.class
│     │              │  │  ├─ FragmentacionService.class
│     │              │  │  ├─ GeneracionRespuestaService.class
│     │              │  │  ├─ ImportacionDatasetRunner.class
│     │              │  │  ├─ RespuestaClinicaService$Registro.class
│     │              │  │  ├─ RespuestaClinicaService$Resultado.class
│     │              │  │  ├─ RespuestaClinicaService$Tipo.class
│     │              │  │  ├─ RespuestaClinicaService.class
│     │              │  │  ├─ SeleccionContextoClinicoService$Campo.class
│     │              │  │  ├─ SeleccionContextoClinicoService$ContextoSeleccionado.class
│     │              │  │  ├─ SeleccionContextoClinicoService$Registro.class
│     │              │  │  ├─ SeleccionContextoClinicoService$TipoConsulta.class
│     │              │  │  └─ SeleccionContextoClinicoService.class
│     │              │  └─ util
│     │              │     └─ SimilitudCoseno.class
│     │              ├─ security
│     │              │  └─ JwtValidationFilter.class
│     │              ├─ SeguimientoEvolutivoApplication.class
│     │              └─ service
│     │                 ├─ AuthService.class
│     │                 ├─ HistorialClinicoService.class
│     │                 └─ MedicoPerfilService.class
│     ├─ generated-sources
│     │  └─ annotations
│     ├─ generated-test-sources
│     │  └─ test-annotations
│     ├─ maven-status
│     │  └─ maven-compiler-plugin
│     │     ├─ compile
│     │     │  └─ default-compile
│     │     │     ├─ createdFiles.lst
│     │     │     └─ inputFiles.lst
│     │     └─ testCompile
│     │        └─ default-testCompile
│     │           ├─ createdFiles.lst
│     │           └─ inputFiles.lst
│     └─ test-classes
│        └─ ec
│           └─ edu
│              └─ tesis
│                 └─ SeguimientoEvolutivo
│                    └─ SeguimientoEvolutivoApplicationTests.class
└─ cleon-evo-web
   ├─ eslint.config.js
   ├─ index.html
   ├─ package-lock.json
   ├─ package.json
   ├─ pnpm-lock.yaml
   ├─ pnpm-workspace.yaml
   ├─ public
   │  ├─ favicon.svg
   │  └─ icons.svg
   ├─ README.md
   ├─ src
   │  ├─ api
   │  │  └─ axiosClient.js
   │  ├─ App.jsx
   │  ├─ App.scss
   │  ├─ assets
   │  │  ├─ hero.png
   │  │  ├─ react.svg
   │  │  └─ vite.svg
   │  ├─ auth
   │  │  ├─ AuthContext.jsx
   │  │  └─ ProtectedRoute.jsx
   │  ├─ components
   │  │  ├─ Chatbot.jsx
   │  │  ├─ ClinicalCards.jsx
   │  │  ├─ Navbar.jsx
   │  │  ├─ Patient.jsx
   │  │  └─ Sidebar.jsx
   │  ├─ index.css
   │  ├─ main.jsx
   │  ├─ pages
   │  │  ├─ Inicio.jsx
   │  │  ├─ Login.jsx
   │  │  └─ Pacientes.jsx
   │  └─ styles
   │     ├─ Chatbot.scss
   │     ├─ Inicio.scss
   │     ├─ Login.scss
   │     └─ Pacientes.scss
   └─ vite.config.js

```