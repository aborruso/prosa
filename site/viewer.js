// Tap a screenshot to see it full screen, then swipe (or use the arrows) through the others of its section.
// Without JavaScript the screenshots simply stay in the page.
const viewer = document.querySelector('#viewer');
const strip = viewer.querySelector('.strip');
const step = (direction) => strip.scrollBy({ left: direction * strip.clientWidth });

for (const shots of document.querySelectorAll('.shots')) {
  const images = [...shots.querySelectorAll('img')];
  images.forEach((image, index) => {
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'zoom';
    button.setAttribute('aria-label', `${viewer.dataset.enlarge}: ${image.closest('figure').querySelector('figcaption').textContent}`);
    image.replaceWith(button);
    button.append(image);
    button.addEventListener('click', () => {
      strip.replaceChildren(...images.map((shot) => {
        const big = document.createElement('img');
        big.src = shot.srcset.split(', ').at(-1).split(' ')[0];
        big.alt = shot.alt;
        return big;
      }));
      viewer.querySelectorAll('.step').forEach((arrow) => { arrow.hidden = images.length < 2; });
      viewer.showModal();
      strip.scrollTo({ left: index * strip.clientWidth, behavior: 'instant' });
    });
  });
}

viewer.querySelector('.close').addEventListener('click', () => viewer.close());
viewer.querySelector('.prev').addEventListener('click', () => step(-1));
viewer.querySelector('.next').addEventListener('click', () => step(1));
// A tap on the dark area around the screenshot closes the viewer.
viewer.addEventListener('click', (event) => { if (event.target === viewer || event.target === strip) viewer.close(); });
