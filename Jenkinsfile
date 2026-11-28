pipeline {
    agent any
    tools {
    maven 'Maven3'
    jdk 'JDK21'
}
    stages {
        stage('Build') { steps { bat 'mvn -B clean package' } }
        stage('Containerize') {
            when { branch 'main' }
            steps { bat 'docker build -t devpath:%BUILD_NUMBER% .' }
        }
    }
    post { always { archiveArtifacts artifacts: 'target/*.jar', fingerprint: true } }
}
