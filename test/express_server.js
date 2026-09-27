// origin.js
const express = require('express');
const app = express();

app.get('/image.png', (req, res) => {
    console.log("--> Origin hit: Processing request...");
    res.type('text/plain').send('This is a static image payload from Origin!');
});

app.listen(9090, () => console.log('Mock Origin running on http://localhost:9090'));